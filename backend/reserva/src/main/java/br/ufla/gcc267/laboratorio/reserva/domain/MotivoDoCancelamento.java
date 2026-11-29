package br.ufla.gcc267.laboratorio.reserva.domain;

/** Por que a reserva foi cancelada (SPEC 0004). */
public enum MotivoDoCancelamento {
    /** O proprio solicitante cancelou (SPEC 0002). */
    SOLICITANTE,
    /** O recurso foi enviado para manutencao (SAGA da SPEC 0004). */
    MANUTENCAO
}
