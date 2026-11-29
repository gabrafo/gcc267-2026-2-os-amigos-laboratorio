package br.ufla.gcc267.laboratorio.chassi.correlacao;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;

/** Liga o filtro de correlation-id em todo servico web. */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class CorrelacaoAutoConfiguration {

    @Bean
    FiltroDeCorrelacao filtroDeCorrelacao() {
        return new FiltroDeCorrelacao();
    }
}
