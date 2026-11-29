package br.ufla.gcc267.laboratorio.reserva.infrastructure;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import br.ufla.gcc267.laboratorio.reserva.application.PublicadorDeEventos;
import br.ufla.gcc267.laboratorio.reserva.domain.EventoDeReserva;

/** Guarda os eventos publicados, para os testes que nao precisam de banco nem de broker. */
public class PublicadorDeEventosEmMemoria implements PublicadorDeEventos {

    private final List<EventoDeReserva> publicados = new CopyOnWriteArrayList<>();

    @Override
    public void publicar(EventoDeReserva evento) {
        publicados.add(evento);
    }

    public List<EventoDeReserva> publicados() {
        return List.copyOf(publicados);
    }
}
