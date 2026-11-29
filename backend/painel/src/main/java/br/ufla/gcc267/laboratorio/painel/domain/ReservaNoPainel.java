package br.ufla.gcc267.laboratorio.painel.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

/** Copia do periodo e do estado de uma reserva, como chegaram no ultimo evento aplicado. */
public record ReservaNoPainel(
        UUID reservaId, UUID recursoId, LocalDateTime inicio, LocalDateTime fim, boolean confirmada,
        Instant atualizadoEm) {

    public Duration duracao() {
        return Duration.between(inicio, fim);
    }
}
