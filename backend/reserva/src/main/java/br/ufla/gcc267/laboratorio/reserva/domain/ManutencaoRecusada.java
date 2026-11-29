package br.ufla.gcc267.laboratorio.reserva.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * O recurso estava em uso quando foi enviado para manutencao: nada foi cancelado, e o Catalogo deve
 * desfazer o envio (compensacao da SAGA, ADR 0008).
 */
public record ManutencaoRecusada(UUID eventoId, UUID recursoId, UUID reservaEmUsoId, Instant ocorridoEm)
        implements EventoDeReserva {

    public static ManutencaoRecusada de(UUID recursoId, Reserva emUso, Instant ocorridoEm) {
        return new ManutencaoRecusada(UUID.randomUUID(), recursoId, emUso.getId(), ocorridoEm);
    }
}
