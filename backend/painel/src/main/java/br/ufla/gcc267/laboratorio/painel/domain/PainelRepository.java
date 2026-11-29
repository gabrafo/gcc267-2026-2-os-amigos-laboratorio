package br.ufla.gcc267.laboratorio.painel.domain;

import java.time.LocalDateTime;
import java.util.List;

public interface PainelRepository {

    /** Grava o recurso, a menos que ja exista uma versao de um evento mais recente (ADR 0009). */
    void gravarRecurso(RecursoNoPainel recurso);

    /** Grava a reserva, a menos que ja exista uma versao de um evento mais recente (ADR 0009). */
    void gravarReserva(ReservaNoPainel reserva);

    List<RecursoNoPainel> listarRecursos();

    /** Reservas confirmadas que ainda nao terminaram em agora. */
    List<ReservaNoPainel> listarConfirmadasQueTerminamDepoisDe(LocalDateTime agora);
}
