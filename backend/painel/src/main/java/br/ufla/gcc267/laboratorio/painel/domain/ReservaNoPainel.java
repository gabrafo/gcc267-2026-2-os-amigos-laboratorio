package br.ufla.gcc267.laboratorio.painel.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

/** Copia do periodo e do estado de uma reserva, como chegaram no ultimo evento aplicado. */
public record ReservaNoPainel(
        UUID reservaId, UUID recursoId, LocalDateTime inicio, LocalDateTime fim, boolean confirmada,
        Instant atualizadoEm) {

    /** Os horarios sao do campus, sem fuso. A duracao e calculada no fuso dele. */
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    public Duration duracao() {
        return Duration.between(inicio.atZone(FUSO), fim.atZone(FUSO));
    }
}
