package br.ufla.gcc267.laboratorio.reserva.infrastructure.mensageria;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Fila da Reserva para os eventos do Catalogo que disparam a SAGA de manutencao, com dead letter
 * queue (ADR 0005, ADR 0008). O exchange do Catalogo e declarado de novo aqui, para que a Reserva
 * suba sem depender dele.
 */
@Configuration
public class MensageriaReservaConfig {

    public static final String EXCHANGE_DO_CATALOGO = "catalogo.eventos";
    public static final String FILA = "reserva.eventos-do-catalogo";
    public static final String FILA_DE_MORTAS = FILA + ".dlq";

    @Bean
    Declarables topologiaDaReserva() {
        TopicExchange catalogo = new TopicExchange(EXCHANGE_DO_CATALOGO, true, false);
        Queue fila = QueueBuilder.durable(FILA)
                .deadLetterExchange("")
                .deadLetterRoutingKey(FILA_DE_MORTAS)
                .build();
        Queue mortas = QueueBuilder.durable(FILA_DE_MORTAS).build();
        Binding ligacao = BindingBuilder.bind(fila).to(catalogo).with("catalogo.recurso-enviado-para-manutencao");
        return new Declarables(catalogo, fila, mortas, ligacao);
    }
}
