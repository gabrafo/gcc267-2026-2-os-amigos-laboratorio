package br.ufla.gcc267.laboratorio.reserva.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReservaRepository {

    void salvar(Reserva reserva);

    Optional<Reserva> buscarPorId(UUID id);

    /** Como buscarPorId, mas impede que outra transacao altere a reserva ate o fim desta. */
    Optional<Reserva> buscarPorIdParaAlterar(UUID id);

    /**
     * Impede, ate o fim da transacao, que outra confirmacao para o mesmo recurso ou para o mesmo
     * solicitante avance. Torna atomicas as verificacoes de conflito e de limite (SPEC 0002).
     */
    void travarAgenda(UUID recursoId, Solicitante solicitante);

    /** Como travarAgenda, so pelo recurso: usada ao cancelar as reservas dele (SPEC 0004). */
    void travarRecurso(UUID recursoId);

    /** Reservas do recurso, ordenadas pelo inicio. */
    List<Reserva> listarPorRecurso(UUID recursoId);

    /** Reservas do solicitante, ordenadas pelo inicio. */
    List<Reserva> listarPorSolicitante(Solicitante solicitante);
}
