package br.ufla.gcc267.laboratorio.reserva.infrastructure;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import br.ufla.gcc267.laboratorio.reserva.application.ConsultaCatalogo;
import br.ufla.gcc267.laboratorio.reserva.domain.Perfil;

/**
 * Adaptador que consulta o servico de Catalogo por HTTP (ADR 0006). E o unico ponto da Reserva que
 * conhece o Catalogo: traduz o Perfil pelo nome e le a resposta com uma classe propria.
 */
@Component
public class ConsultaCatalogoHttp implements ConsultaCatalogo {

    private static final String ELEGIBILIDADE = "/api/catalogo/recursos/{id}/elegibilidade?perfil={perfil}";

    private final RestClient catalogo;

    public ConsultaCatalogoHttp(@Value("${laboratorio.catalogo.url}") String url) {
        this.catalogo = RestClient.builder().baseUrl(url).build();
    }

    record ElegibilidadeRecebida(boolean reservavel) {
    }

    @Override
    public Situacao consultar(UUID recursoId, Perfil perfil) {
        try {
            ElegibilidadeRecebida resposta = catalogo.get()
                    .uri(ELEGIBILIDADE, recursoId, perfil.name())
                    .retrieve()
                    .body(ElegibilidadeRecebida.class);
            return resposta != null && resposta.reservavel() ? Situacao.RESERVAVEL : Situacao.NAO_RESERVAVEL;
        } catch (HttpClientErrorException.NotFound e) {
            return Situacao.INEXISTENTE;
        }
    }
}
