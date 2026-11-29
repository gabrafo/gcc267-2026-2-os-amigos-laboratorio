package br.ufla.gcc267.laboratorio.catalogo.application;

import br.ufla.gcc267.laboratorio.catalogo.domain.EventoDeRecurso;
import br.ufla.gcc267.laboratorio.catalogo.domain.TipoDeEventoDeRecurso;

/**
 * Porta de saida dos eventos do Catalogo. Precisa ser chamada dentro da transacao que grava o
 * recurso: o evento so existe se a mudanca existir (ADR 0005).
 */
public interface PublicadorDeEventos {

    void publicar(TipoDeEventoDeRecurso tipo, EventoDeRecurso evento);
}
