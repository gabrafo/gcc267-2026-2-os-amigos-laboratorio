package br.ufla.gcc267.laboratorio.reserva.infrastructure.mensageria;

import org.springframework.stereotype.Component;

import br.ufla.gcc267.laboratorio.chassi.outbox.Outbox;
import br.ufla.gcc267.laboratorio.reserva.application.PublicadorDeEventos;
import br.ufla.gcc267.laboratorio.reserva.domain.EventoDeReserva;
import br.ufla.gcc267.laboratorio.reserva.domain.ManutencaoRecusada;
import br.ufla.gcc267.laboratorio.reserva.domain.ReservaCancelada;
import br.ufla.gcc267.laboratorio.reserva.domain.ReservaConfirmada;

/**
 * Publica os eventos da Reserva pelo Outbox do chassi, na tabela reserva.outbox e no exchange
 * reserva.eventos (ADR 0005). Aqui fica so o que e da Reserva: o tipo e a routing key de cada evento.
 */
@Component
public class OutboxDaReserva implements PublicadorDeEventos {

    private final Outbox outbox;

    public OutboxDaReserva(Outbox outbox) {
        this.outbox = outbox;
    }

    @Override
    public void publicar(EventoDeReserva evento) {
        outbox.gravar(evento.eventoId(), evento.getClass().getSimpleName(), routingKey(evento), evento);
    }

    private static String routingKey(EventoDeReserva evento) {
        return switch (evento) {
            case ReservaConfirmada confirmada -> "reserva.confirmada";
            case ReservaCancelada cancelada -> "reserva.cancelada";
            case ManutencaoRecusada recusada -> "reserva.manutencao-recusada";
        };
    }
}
