package br.ufla.gcc267.laboratorio.reserva.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Fato da Reserva que interessa a outros contextos. Sai pelo Outbox (ADR 0005); o formato publicado
 * e o contrato das SPECs 0003 e 0004.
 */
public sealed interface EventoDeReserva permits ReservaConfirmada, ReservaCancelada, ManutencaoRecusada {

    UUID eventoId();

    Instant ocorridoEm();
}
