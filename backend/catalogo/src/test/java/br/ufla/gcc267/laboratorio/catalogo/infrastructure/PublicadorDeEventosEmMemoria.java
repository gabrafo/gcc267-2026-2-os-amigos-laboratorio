package br.ufla.gcc267.laboratorio.catalogo.infrastructure;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import br.ufla.gcc267.laboratorio.catalogo.application.PublicadorDeEventos;
import br.ufla.gcc267.laboratorio.catalogo.domain.EventoDeRecurso;
import br.ufla.gcc267.laboratorio.catalogo.domain.TipoDeEventoDeRecurso;

/** Guarda os eventos publicados, para os testes que nao precisam de banco nem de broker. */
public class PublicadorDeEventosEmMemoria implements PublicadorDeEventos {

    private final List<Map.Entry<TipoDeEventoDeRecurso, EventoDeRecurso>> publicados = new CopyOnWriteArrayList<>();

    @Override
    public void publicar(TipoDeEventoDeRecurso tipo, EventoDeRecurso evento) {
        publicados.add(Map.entry(tipo, evento));
    }

    public List<TipoDeEventoDeRecurso> tipos() {
        return publicados.stream().map(Map.Entry::getKey).toList();
    }

    public EventoDeRecurso ultimo() {
        return publicados.getLast().getValue();
    }
}
