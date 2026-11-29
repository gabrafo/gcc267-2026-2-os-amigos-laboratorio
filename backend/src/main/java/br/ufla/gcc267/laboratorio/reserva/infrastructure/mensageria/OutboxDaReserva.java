package br.ufla.gcc267.laboratorio.reserva.infrastructure.mensageria;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.json.JsonMapper;

import br.ufla.gcc267.laboratorio.reserva.application.PublicadorDeEventos;
import br.ufla.gcc267.laboratorio.reserva.domain.EventoDeReserva;
import br.ufla.gcc267.laboratorio.reserva.domain.ReservaCancelada;
import br.ufla.gcc267.laboratorio.reserva.domain.ReservaConfirmada;

/**
 * Publica um evento gravando-o na tabela reserva.outbox. Nao fala com o broker: quem envia e o
 * RelayDoOutbox. MANDATORY garante que a gravacao acontece na transacao de quem alterou a reserva.
 */
@Component
public class OutboxDaReserva implements PublicadorDeEventos {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    public OutboxDaReserva(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void publicar(EventoDeReserva evento) {
        jdbc.sql("""
                INSERT INTO reserva.outbox (id, tipo, routing_key, payload)
                VALUES (:id, :tipo, :routingKey, CAST(:payload AS jsonb))
                """)
                .param("id", evento.eventoId())
                .param("tipo", evento.getClass().getSimpleName())
                .param("routingKey", routingKey(evento))
                .param("payload", json.writeValueAsString(evento))
                .update();
    }

    private static String routingKey(EventoDeReserva evento) {
        return switch (evento) {
            case ReservaConfirmada confirmada -> "reserva.confirmada";
            case ReservaCancelada cancelada -> "reserva.cancelada";
        };
    }
}
