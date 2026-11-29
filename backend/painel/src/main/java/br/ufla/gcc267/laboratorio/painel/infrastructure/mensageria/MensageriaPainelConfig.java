package br.ufla.gcc267.laboratorio.painel.infrastructure.mensageria;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Fila do Painel, ligada aos eventos de recurso do Catalogo e aos de reserva da Reserva, com dead
 * letter queue (ADR 0005, ADR 0009). Os exchanges sao declarados de novo aqui, para que o Painel suba
 * sem depender dos outros servicos.
 */
@Configuration
public class MensageriaPainelConfig {

    public static final String EXCHANGE_DO_CATALOGO = "catalogo.eventos";
    public static final String EXCHANGE_DA_RESERVA = "reserva.eventos";
    public static final String FILA = "painel.eventos";
    public static final String FILA_DE_MORTAS = FILA + ".dlq";

    @Bean
    Declarables topologiaDoPainel() {
        TopicExchange catalogo = new TopicExchange(EXCHANGE_DO_CATALOGO, true, false);
        TopicExchange reserva = new TopicExchange(EXCHANGE_DA_RESERVA, true, false);
        Queue fila = QueueBuilder.durable(FILA)
                .deadLetterExchange("")
                .deadLetterRoutingKey(FILA_DE_MORTAS)
                .build();
        Queue mortas = QueueBuilder.durable(FILA_DE_MORTAS).build();
        return new Declarables(catalogo, reserva, fila, mortas,
                BindingBuilder.bind(fila).to(catalogo).with("catalogo.#"),
                BindingBuilder.bind(fila).to(reserva).with("reserva.confirmada"),
                BindingBuilder.bind(fila).to(reserva).with("reserva.cancelada"));
    }
}
