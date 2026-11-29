package br.ufla.gcc267.laboratorio.chassi.correlacao;

import java.io.IOException;

import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

/** Repassa o correlation-id da operacao em andamento nas chamadas HTTP a outros servicos. */
public class PropagacaoDeCorrelacao implements ClientHttpRequestInterceptor {

    @Override
    public ClientHttpResponse intercept(HttpRequest requisicao, byte[] corpo, ClientHttpRequestExecution execucao)
            throws IOException {
        String id = Correlacao.atual();
        if (id != null) {
            requisicao.getHeaders().set(Correlacao.CABECALHO, id);
        }
        return execucao.execute(requisicao, corpo);
    }
}
