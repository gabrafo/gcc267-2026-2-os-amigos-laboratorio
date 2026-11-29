package br.ufla.gcc267.laboratorio.reserva.domain;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

public record ReservaCancelada(
        UUID eventoId,
        UUID reservaId,
        UUID recursoId,
        String solicitante,
        Perfil perfil,
        LocalDateTime inicio,
        LocalDateTime fim,
        Instant ocorridoEm) implements EventoDeReserva {

    public static ReservaCancelada de(Reserva reserva, Instant ocorridoEm) {
        return new ReservaCancelada(
                UUID.randomUUID(),
                reserva.getId(),
                reserva.getRecursoId(),
                reserva.getSolicitante().identificacao(),
                reserva.getPerfil(),
                reserva.getPeriodo().inicio(),
                reserva.getPeriodo().fim(),
                ocorridoEm);
    }
}
