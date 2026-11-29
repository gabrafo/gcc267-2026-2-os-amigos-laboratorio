package br.ufla.gcc267.laboratorio.notificacao.infrastructure.mensageria;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Fila da Notificacao ligada ao exchange de eventos da Reserva, com dead letter queue (ADR 0005).
 * O exchange e declarado de novo aqui para que a Notificacao suba sem depender da Reserva.
 */
@Configuration
public class MensageriaNotificacaoConfig {

    public static final String EXCHANGE_DA_RESERVA = "reserva.eventos";
    public static final String FILA = "notificacao.eventos-de-reserva";
    public static final String FILA_DE_MORTAS = FILA + ".dlq";

    @Bean
    Declarables topologiaDaNotificacao() {
        TopicExchange reserva = new TopicExchange(EXCHANGE_DA_RESERVA, true, false);
        // Mensagem rejeitada sem nova tentativa vai para a DLQ pelo exchange padrao.
        Queue fila = QueueBuilder.durable(FILA)
                .deadLetterExchange("")
                .deadLetterRoutingKey(FILA_DE_MORTAS)
                .build();
        Queue mortas = QueueBuilder.durable(FILA_DE_MORTAS).build();
        Binding ligacao = BindingBuilder.bind(fila).to(reserva).with("reserva.#");
        return new Declarables(reserva, fila, mortas, ligacao);
    }
}
