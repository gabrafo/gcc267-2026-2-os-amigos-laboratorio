package br.ufla.gcc267.laboratorio.chassi.mensageria;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Liga o registro de mensagens processadas em todo servico que define a tabela dele. */
@AutoConfiguration
@ConditionalOnProperty(prefix = "laboratorio.mensagens-processadas", name = "tabela")
public class MensageriaAutoConfiguration {

    @Bean
    RegistroDeMensagensProcessadas registroDeMensagensProcessadas(
            JdbcClient jdbc, @Value("${laboratorio.mensagens-processadas.tabela}") String tabela) {
        return new RegistroDeMensagensProcessadas(jdbc, tabela);
    }
}
