package br.ufla.gcc267.laboratorio.reserva.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;

import br.ufla.gcc267.laboratorio.reserva.application.CatalogoIndisponivelException;
import br.ufla.gcc267.laboratorio.reserva.application.ConsultaCatalogo.Situacao;
import br.ufla.gcc267.laboratorio.reserva.domain.Perfil;

/**
 * A consulta ao Catalogo contra um servidor HTTP de verdade, que simula as respostas e as falhas
 * (ADR 0007). Os tempos sao curtos para o teste ser rapido: 300 ms de timeout de resposta e 1 s com o
 * circuito aberto.
 */
class ConsultaCatalogoHttpTest {

    private static final Duration TIMEOUT = Duration.ofMillis(300);
    private static final Duration ESPERA_COM_CIRCUITO_ABERTO = Duration.ofSeconds(1);

    /** Como o Catalogo simulado responde: status e corpo, ou demora mais que o timeout. */
    private record Resposta(int status, String corpo, boolean demora) {
    }

    private final AtomicReference<Resposta> proxima = new AtomicReference<>();
    private final AtomicInteger chamadas = new AtomicInteger();
    private HttpServer servidor;
    private ConsultaCatalogoHttp consulta;

    @BeforeEach
    void subirCatalogoSimulado() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/api/catalogo/recursos", this::responder);
        // Uma thread por requisicao: uma resposta lenta nao segura as tentativas seguintes.
        servidor.setExecutor(Executors.newCachedThreadPool());
        servidor.start();
        consulta = new ConsultaCatalogoHttp(
                "http://127.0.0.1:" + servidor.getAddress().getPort(), TIMEOUT, ESPERA_COM_CIRCUITO_ABERTO);
        respondendo(200, "{\"reservavel\": true}");
    }

    @AfterEach
    void derrubarCatalogoSimulado() {
        servidor.stop(0);
    }

    private void responder(HttpExchange troca) throws IOException {
        chamadas.incrementAndGet();
        Resposta resposta = proxima.get();
        if (resposta.demora()) {
            try {
                Thread.sleep(TIMEOUT.multipliedBy(3).toMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        byte[] corpo = resposta.corpo().getBytes(StandardCharsets.UTF_8);
        troca.getResponseHeaders().add("Content-Type", "application/json");
        troca.sendResponseHeaders(resposta.status(), corpo.length);
        troca.getResponseBody().write(corpo);
        troca.close();
    }

    private void respondendo(int status, String corpo) {
        proxima.set(new Resposta(status, corpo, false));
    }

    private Situacao consultar() {
        return consulta.consultar(UUID.randomUUID(), Perfil.DOCENTE);
    }

    @Test
    void traduzAsRespostasDoCatalogo() {
        assertThat(consultar()).isEqualTo(Situacao.RESERVAVEL);

        respondendo(200, "{\"reservavel\": false}");
        assertThat(consultar()).isEqualTo(Situacao.NAO_RESERVAVEL);

        respondendo(404, "{\"mensagem\": \"Recurso não encontrado.\"}");
        chamadas.set(0);
        assertThat(consultar()).isEqualTo(Situacao.INEXISTENTE);
        assertThat(chamadas).as("404 nao e falha: sem nova tentativa").hasValue(1);
    }

    @Test
    void erro5xxETentadoTresVezesAntesDeDesistir() {
        respondendo(500, "{}");

        assertThatThrownBy(this::consultar).isInstanceOf(CatalogoIndisponivelException.class);
        assertThat(chamadas).hasValue(3);
    }

    @Test
    void catalogoLentoEstouraOTimeout() {
        proxima.set(new Resposta(200, "{\"reservavel\": true}", true));

        long inicio = System.nanoTime();
        assertThatThrownBy(this::consultar).isInstanceOf(CatalogoIndisponivelException.class);
        Duration duracao = Duration.ofNanos(System.nanoTime() - inicio);

        assertThat(chamadas).hasValue(3);
        assertThat(duracao).as("3 timeouts de 300 ms mais as esperas, e nao a demora do servidor")
                .isLessThan(Duration.ofMillis(2_500));
    }

    @Test
    void catalogoForaDoArViraIndisponivel() {
        servidor.stop(0);

        assertThatThrownBy(this::consultar).isInstanceOf(CatalogoIndisponivelException.class);
    }

    @Test
    void circuitoAbreRecusaSemChamarEDepoisSeRecupera() {
        respondendo(500, "{}");
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(this::consultar).isInstanceOf(CatalogoIndisponivelException.class);
        }
        assertThat(consulta.estadoDoCircuito()).isEqualTo(CircuitBreaker.State.OPEN);

        // Aberto: recusa na hora, mesmo que o Catalogo ja tenha voltado, e sem chamar o servidor.
        respondendo(200, "{\"reservavel\": true}");
        chamadas.set(0);
        assertThatThrownBy(this::consultar).isInstanceOf(CatalogoIndisponivelException.class);
        assertThat(chamadas).hasValue(0);

        // Passada a espera, deixa as chamadas de teste passarem e fecha de novo.
        await().atMost(Duration.ofSeconds(5)).pollDelay(ESPERA_COM_CIRCUITO_ABERTO)
                .untilAsserted(() -> assertThat(consultar()).isEqualTo(Situacao.RESERVAVEL));
        consultar();
        consultar();
        assertThat(consulta.estadoDoCircuito()).isEqualTo(CircuitBreaker.State.CLOSED);
    }
}
