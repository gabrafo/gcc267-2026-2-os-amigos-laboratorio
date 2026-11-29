package br.ufla.gcc267.laboratorio.reserva.infrastructure.mensageria;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Exchange em que a Reserva publica os seus eventos (ADR 0005). O relay roda agendado. */
@Configuration
@EnableScheduling
public class MensageriaReservaConfig {

    public static final String EXCHANGE = "reserva.eventos";

    @Bean
    TopicExchange exchangeDaReserva() {
        return new TopicExchange(EXCHANGE, true, false);
    }
}
