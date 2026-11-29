package br.ufla.gcc267.laboratorio.reserva.domain;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

public record ReservaConfirmada(
        UUID eventoId,
        UUID reservaId,
        UUID recursoId,
        String solicitante,
        Perfil perfil,
        LocalDateTime inicio,
        LocalDateTime fim,
        Instant ocorridoEm) implements EventoDeReserva {

    public static ReservaConfirmada de(Reserva reserva, Instant ocorridoEm) {
        return new ReservaConfirmada(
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
