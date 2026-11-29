package br.ufla.gcc267.laboratorio.reserva.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Fato da Reserva que interessa a outros contextos. Sai pelo Outbox (ADR 0005); o formato publicado
 * e o contrato da SPEC 0003.
 */
public sealed interface EventoDeReserva permits ReservaConfirmada, ReservaCancelada {

    UUID eventoId();

    UUID reservaId();

    Instant ocorridoEm();
}
