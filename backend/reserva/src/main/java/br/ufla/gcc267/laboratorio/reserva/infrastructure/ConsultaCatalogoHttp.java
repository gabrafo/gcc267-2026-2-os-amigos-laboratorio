package br.ufla.gcc267.laboratorio.reserva.infrastructure;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;

import br.ufla.gcc267.laboratorio.chassi.correlacao.PropagacaoDeCorrelacao;
import br.ufla.gcc267.laboratorio.reserva.application.CatalogoIndisponivelException;
import br.ufla.gcc267.laboratorio.reserva.application.ConsultaCatalogo;
import br.ufla.gcc267.laboratorio.reserva.domain.Perfil;

/**
 * Adaptador que consulta o servico de Catalogo por HTTP (ADR 0006). E o unico ponto da Reserva que
 * conhece o Catalogo: traduz o Perfil pelo nome e le a resposta com uma classe propria.
 *
 * <p>A chamada tem timeout, retry e circuit breaker, com o retry dentro do circuito: uma consulta que
 * esgota as tentativas conta como uma falha so (ADR 0007).
 */
@Component
public class ConsultaCatalogoHttp implements ConsultaCatalogo {

    private static final Logger LOG = LoggerFactory.getLogger(ConsultaCatalogoHttp.class);

    private static final String ELEGIBILIDADE = "/api/catalogo/recursos/{id}/elegibilidade?perfil={perfil}";

    private static final Duration TIMEOUT_DE_CONEXAO = Duration.ofSeconds(1);
    private static final int TENTATIVAS = 3;
    private static final Duration ESPERA_ENTRE_TENTATIVAS = Duration.ofMillis(200);
    private static final int JANELA_DO_CIRCUITO = 10;
    private static final int MINIMO_DE_CHAMADAS = 5;
    private static final float PERCENTUAL_DE_FALHAS = 50;
    private static final int CHAMADAS_DE_TESTE = 3;

    /** Falha de rede, timeout ou erro 5xx: vale tentar de novo. Um 4xx nao muda na segunda tentativa. */
    private static final Predicate<Throwable> FALHA_TRANSITORIA =
            erro -> erro instanceof ResourceAccessException || erro instanceof HttpServerErrorException;

    private final RestClient catalogo;
    private final Retry retry;
    private final CircuitBreaker circuito;

    public ConsultaCatalogoHttp(
            @Value("${laboratorio.catalogo.url}") String url,
            @Value("${laboratorio.catalogo.timeout-de-resposta:2s}") Duration timeoutDeResposta,
            @Value("${laboratorio.catalogo.espera-com-circuito-aberto:10s}") Duration esperaComCircuitoAberto) {
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(TIMEOUT_DE_CONEXAO).build());
        fabrica.setReadTimeout(timeoutDeResposta);
        this.catalogo = RestClient.builder()
                .baseUrl(url)
                .requestFactory(fabrica)
                .requestInterceptor(new PropagacaoDeCorrelacao())
                .build();

        this.retry = Retry.of("catalogo", RetryConfig.custom()
                .maxAttempts(TENTATIVAS)
                .waitDuration(ESPERA_ENTRE_TENTATIVAS)
                .retryOnException(FALHA_TRANSITORIA)
                .build());
        this.circuito = CircuitBreaker.of("catalogo", CircuitBreakerConfig.custom()
                .slidingWindowSize(JANELA_DO_CIRCUITO)
                .minimumNumberOfCalls(MINIMO_DE_CHAMADAS)
                .failureRateThreshold(PERCENTUAL_DE_FALHAS)
                .waitDurationInOpenState(esperaComCircuitoAberto)
                .permittedNumberOfCallsInHalfOpenState(CHAMADAS_DE_TESTE)
                .recordException(FALHA_TRANSITORIA)
                .build());
        circuito.getEventPublisher().onStateTransition(evento -> LOG.warn(
                "Circuito da consulta ao Catálogo: {}.", evento.getStateTransition()));
    }

    record ElegibilidadeRecebida(boolean reservavel) {
    }

    @Override
    public Situacao consultar(UUID recursoId, Perfil perfil) {
        Supplier<Situacao> protegida = CircuitBreaker.decorateSupplier(circuito,
                Retry.decorateSupplier(retry, () -> chamar(recursoId, perfil)));
        try {
            return protegida.get();
        } catch (CallNotPermittedException e) {
            throw new CatalogoIndisponivelException(e);
        } catch (RuntimeException e) {
            if (FALHA_TRANSITORIA.test(e)) {
                throw new CatalogoIndisponivelException(e);
            }
            throw e;
        }
    }

    /** Estado atual do circuito, para os testes e para diagnostico. */
    public CircuitBreaker.State estadoDoCircuito() {
        return circuito.getState();
    }

    private Situacao chamar(UUID recursoId, Perfil perfil) {
        try {
            ElegibilidadeRecebida resposta = catalogo.get()
                    .uri(ELEGIBILIDADE, recursoId, perfil.name())
                    .retrieve()
                    .body(ElegibilidadeRecebida.class);
            return resposta != null && resposta.reservavel() ? Situacao.RESERVAVEL : Situacao.NAO_RESERVAVEL;
        } catch (HttpClientErrorException.NotFound e) {
            // Recurso inexistente e uma resposta valida do Catalogo, nao uma falha.
            return Situacao.INEXISTENTE;
        }
    }
}
