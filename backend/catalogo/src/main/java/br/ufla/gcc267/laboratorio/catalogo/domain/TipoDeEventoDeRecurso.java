package br.ufla.gcc267.laboratorio.catalogo.domain;

/** O que aconteceu com o recurso (SPEC 0004). */
public enum TipoDeEventoDeRecurso {
    RECURSO_CADASTRADO,
    RECURSO_ENVIADO_PARA_MANUTENCAO,
    RECURSO_LIBERADO,
    RECURSO_BAIXADO,
    /** Compensacao da SAGA de manutencao (ADR 0008). */
    MANUTENCAO_REVERTIDA
}
