package br.ufla.gcc267.laboratorio.catalogo.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Fato do Catalogo que interessa a outros contextos, com os dados do recurso depois da mudanca: quem
 * consome nao precisa consultar o Catalogo (SPEC 0004, ADR 0009).
 */
public record EventoDeRecurso(
        UUID eventoId,
        UUID recursoId,
        String nome,
        TipoRecurso tipo,
        String localizacao,
        int capacidade,
        EstadoOperacional estado,
        Instant ocorridoEm) {

    public static EventoDeRecurso de(Recurso recurso, Instant ocorridoEm) {
        return new EventoDeRecurso(
                UUID.randomUUID(),
                recurso.getId(),
                recurso.getNome(),
                recurso.getTipo(),
                recurso.getLocalizacao(),
                recurso.getCapacidade(),
                recurso.getEstado(),
                ocorridoEm);
    }
}
