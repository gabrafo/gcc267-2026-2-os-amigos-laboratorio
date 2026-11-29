package br.ufla.gcc267.laboratorio.reserva.application;

import br.ufla.gcc267.laboratorio.reserva.domain.EventoDeReserva;

/**
 * Porta de saida dos eventos da Reserva. Precisa ser chamada dentro da transacao que grava a
 * reserva: o evento so existe se a reserva existir (ADR 0005).
 */
public interface PublicadorDeEventos {

    void publicar(EventoDeReserva evento);
}
