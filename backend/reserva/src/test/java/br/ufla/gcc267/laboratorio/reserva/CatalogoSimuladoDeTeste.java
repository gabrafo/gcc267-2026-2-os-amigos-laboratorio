package br.ufla.gcc267.laboratorio.reserva;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import br.ufla.gcc267.laboratorio.reserva.infrastructure.ConsultaCatalogoEmMemoria;

/**
 * Substitui, nos testes de integracao, a consulta HTTP ao servico de Catalogo. A chamada HTTP de
 * verdade e testada em ConsultaCatalogoHttpTest, e o fluxo entre servicos, no teste de ponta a ponta.
 */
@TestConfiguration(proxyBeanMethods = false)
public class CatalogoSimuladoDeTeste {

    @Bean
    @Primary
    ConsultaCatalogoEmMemoria catalogoSimulado() {
        return new ConsultaCatalogoEmMemoria();
    }
}
