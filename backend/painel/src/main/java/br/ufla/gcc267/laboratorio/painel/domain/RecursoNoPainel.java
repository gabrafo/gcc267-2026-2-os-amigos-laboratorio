package br.ufla.gcc267.laboratorio.painel.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Copia dos dados de um recurso do Catalogo, como chegaram no ultimo evento aplicado. Tipo e estado
 * ficam como texto: o Painel so os exibe, nao aplica regra sobre eles.
 */
public record RecursoNoPainel(
        UUID recursoId, String nome, String tipo, String localizacao, int capacidade, String estado,
        Instant atualizadoEm) {
}
