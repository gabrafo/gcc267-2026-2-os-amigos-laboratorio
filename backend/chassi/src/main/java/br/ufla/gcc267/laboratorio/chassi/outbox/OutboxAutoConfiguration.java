package br.ufla.gcc267.laboratorio.chassi.outbox;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.EnableScheduling;

import tools.jackson.databind.json.JsonMapper;

/**
 * Liga o Outbox em todo servico que define laboratorio.outbox.tabela: a gravacao, o relay agendado
 * e o exchange em que o servico publica.
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "laboratorio.outbox", name = "tabela")
@EnableConfigurationProperties(OutboxProperties.class)
@EnableScheduling
public class OutboxAutoConfiguration {

    @Bean
    Outbox outbox(JdbcClient jdbc, JsonMapper json, OutboxProperties propriedades) {
        return new Outbox(jdbc, json, propriedades);
    }

    @Bean
    RelayDoOutbox relayDoOutbox(JdbcClient jdbc, RabbitTemplate rabbit, OutboxProperties propriedades) {
        return new RelayDoOutbox(jdbc, rabbit, propriedades);
    }

    @Bean
    TopicExchange exchangeDoServico(OutboxProperties propriedades) {
        return new TopicExchange(propriedades.exchange(), true, false);
    }
}
