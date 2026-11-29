package br.ufla.gcc267.laboratorio.reserva.infrastructure;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.ufla.gcc267.laboratorio.reserva.application.ConflitoDeAgendaException;
import br.ufla.gcc267.laboratorio.reserva.domain.EstadoReserva;
import br.ufla.gcc267.laboratorio.reserva.domain.Perfil;
import br.ufla.gcc267.laboratorio.reserva.domain.Periodo;
import br.ufla.gcc267.laboratorio.reserva.domain.Reserva;
import br.ufla.gcc267.laboratorio.reserva.domain.ReservaRepository;
import br.ufla.gcc267.laboratorio.reserva.domain.Solicitante;

/** Guarda as reservas no schema reserva do PostgreSQL (ADR 0004). */
@Repository
public class ReservaRepositoryJdbc implements ReservaRepository {

    private static final String COLUNAS = "id, recurso_id, solicitante, perfil, inicio, fim, estado";
    private static final String POR_INICIO = "ORDER BY inicio, id";

    /** SQLSTATE do PostgreSQL para violacao de exclusion constraint. */
    private static final String VIOLACAO_DE_EXCLUSAO = "23P01";

    private final JdbcClient jdbc;

    public ReservaRepositoryJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void salvar(Reserva reserva) {
        try {
            jdbc.sql("""
                    INSERT INTO reserva.reserva (id, recurso_id, solicitante, perfil, inicio, fim, estado)
                    VALUES (:id, :recursoId, :solicitante, :perfil, :inicio, :fim, :estado)
                    ON CONFLICT (id) DO UPDATE SET estado = EXCLUDED.estado
                    """)
                    .param("id", reserva.getId())
                    .param("recursoId", reserva.getRecursoId())
                    .param("solicitante", reserva.getSolicitante().identificacao())
                    .param("perfil", reserva.getPerfil().name())
                    .param("inicio", reserva.getPeriodo().inicio())
                    .param("fim", reserva.getPeriodo().fim())
                    .param("estado", reserva.getEstado().name())
                    .update();
        } catch (DataIntegrityViolationException e) {
            if (e.getMostSpecificCause() instanceof SQLException sql
                    && VIOLACAO_DE_EXCLUSAO.equals(sql.getSQLState())) {
                throw new ConflitoDeAgendaException();
            }
            throw e;
        }
    }

    @Override
    public Optional<Reserva> buscarPorId(UUID id) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM reserva.reserva WHERE id = :id")
                .param("id", id)
                .query(ReservaRepositoryJdbc::ler)
                .optional();
    }

    @Override
    public Optional<Reserva> buscarPorIdParaAlterar(UUID id) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM reserva.reserva WHERE id = :id FOR UPDATE")
                .param("id", id)
                .query(ReservaRepositoryJdbc::ler)
                .optional();
    }

    /**
     * Advisory locks de transacao: liberados sozinhos no commit ou no rollback. A ordem e sempre
     * recurso e depois solicitante, para que duas transacoes nao esperem uma pela outra.
     */
    @Override
    public void travarAgenda(UUID recursoId, Solicitante solicitante) {
        travarRecurso(recursoId);
        travar("reserva.solicitante:" + solicitante.identificacao());
    }

    @Override
    public void travarRecurso(UUID recursoId) {
        travar("reserva.recurso:" + recursoId);
    }

    private void travar(String chave) {
        jdbc.sql("SELECT pg_advisory_xact_lock(hashtextextended(:chave, 0))")
                .param("chave", chave)
                .query()
                .listOfRows();
    }

    @Override
    public List<Reserva> listarPorRecurso(UUID recursoId) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM reserva.reserva WHERE recurso_id = :recursoId " + POR_INICIO)
                .param("recursoId", recursoId)
                .query(ReservaRepositoryJdbc::ler)
                .list();
    }

    @Override
    public List<Reserva> listarPorSolicitante(Solicitante solicitante) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM reserva.reserva WHERE solicitante = :solicitante " + POR_INICIO)
                .param("solicitante", solicitante.identificacao())
                .query(ReservaRepositoryJdbc::ler)
                .list();
    }

    private static Reserva ler(ResultSet linha, int numero) throws SQLException {
        return Reserva.reconstituir(
                linha.getObject("id", UUID.class),
                linha.getObject("recurso_id", UUID.class),
                new Solicitante(linha.getString("solicitante")),
                Perfil.valueOf(linha.getString("perfil")),
                new Periodo(
                        linha.getObject("inicio", LocalDateTime.class),
                        linha.getObject("fim", LocalDateTime.class)),
                EstadoReserva.valueOf(linha.getString("estado")));
    }
}
