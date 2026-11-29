package br.ufla.gcc267.laboratorio.chassi.correlacao;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

class CorrelacaoTest {

    @Test
    void aceitaIdentificadorValidoETrocaOInvalido() {
        assertThat(Correlacao.validarOuGerar("4f1c2e7a9b")).isEqualTo("4f1c2e7a9b");
        assertThat(Correlacao.validarOuGerar(null)).hasSize(36);
        assertThat(Correlacao.validarOuGerar("abc\nlinha forjada no log")).hasSize(36);
    }

    @Test
    void executarComDevolveOMdcComoEstava() {
        AtomicReference<String> durante = new AtomicReference<>();

        Correlacao.executarCom("externo",
                () -> Correlacao.executarCom("interno", () -> durante.set(Correlacao.atual())));

        assertThat(durante).hasValue("interno");
        assertThat(Correlacao.atual()).isNull();
    }

    @Test
    void filtroUsaOCabecalhoRecebidoEDevolveNaResposta() throws Exception {
        MockHttpServletRequest requisicao = new MockHttpServletRequest();
        requisicao.addHeader(Correlacao.CABECALHO, "abc123");
        MockHttpServletResponse resposta = new MockHttpServletResponse();
        AtomicReference<String> durante = new AtomicReference<>();

        new FiltroDeCorrelacao().doFilter(requisicao, resposta,
                new MockFilterChain(new HttpServlet() {
                    @Override
                    protected void service(HttpServletRequest req, HttpServletResponse res) {
                        durante.set(Correlacao.atual());
                    }
                }));

        assertThat(durante).hasValue("abc123");
        assertThat(resposta.getHeader(Correlacao.CABECALHO)).isEqualTo("abc123");
        assertThat(Correlacao.atual()).isNull();
    }

    @Test
    void filtroCriaIdentificadorQuandoNaoRecebe() throws Exception {
        MockHttpServletResponse resposta = new MockHttpServletResponse();

        new FiltroDeCorrelacao().doFilter(new MockHttpServletRequest(), resposta, new MockFilterChain());

        assertThat(resposta.getHeader(Correlacao.CABECALHO)).hasSize(36);
    }
}
