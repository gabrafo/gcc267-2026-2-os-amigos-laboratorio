package br.ufla.gcc267.laboratorio.catalogo.infrastructure.mensageria;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Fila do Catalogo para o evento da Reserva que pede a compensacao da SAGA de manutencao, com dead
 * letter queue (ADR 0005, ADR 0008). O exchange da Reserva e declarado de novo aqui, para que o
 * Catalogo suba sem depender dela.
 */
@Configuration
public class MensageriaCatalogoConfig {

    public static final String EXCHANGE_DA_RESERVA = "reserva.eventos";
    public static final String FILA = "catalogo.eventos-da-reserva";
    public static final String FILA_DE_MORTAS = FILA + ".dlq";

    @Bean
    Declarables topologiaDoCatalogo() {
        TopicExchange reserva = new TopicExchange(EXCHANGE_DA_RESERVA, true, false);
        Queue fila = QueueBuilder.durable(FILA)
                .deadLetterExchange("")
                .deadLetterRoutingKey(FILA_DE_MORTAS)
                .build();
        Queue mortas = QueueBuilder.durable(FILA_DE_MORTAS).build();
        Binding ligacao = BindingBuilder.bind(fila).to(reserva).with("reserva.manutencao-recusada");
        return new Declarables(reserva, fila, mortas, ligacao);
    }
}
