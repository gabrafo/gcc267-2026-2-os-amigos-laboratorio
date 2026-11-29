package br.ufla.gcc267.laboratorio.chassi.correlacao;

import java.io.IOException;

import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Le o X-Correlation-Id da requisicao (ou cria um) e o mantem no MDC enquanto ela e atendida. Devolve
 * o mesmo identificador na resposta, para o cliente poder informa-lo ao pedir ajuda.
 */
public class FiltroDeCorrelacao extends OncePerRequestFilter implements Ordered {

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        String id = Correlacao.validarOuGerar(requisicao.getHeader(Correlacao.CABECALHO));
        resposta.setHeader(Correlacao.CABECALHO, id);
        String anterior = Correlacao.atual();
        MDC.put(Correlacao.CHAVE_NO_LOG, id);
        try {
            cadeia.doFilter(requisicao, resposta);
        } finally {
            if (anterior == null) {
                MDC.remove(Correlacao.CHAVE_NO_LOG);
            } else {
                MDC.put(Correlacao.CHAVE_NO_LOG, anterior);
            }
        }
    }

    /** Antes de todos os outros filtros, para que tudo o que for logado ja tenha o identificador. */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
