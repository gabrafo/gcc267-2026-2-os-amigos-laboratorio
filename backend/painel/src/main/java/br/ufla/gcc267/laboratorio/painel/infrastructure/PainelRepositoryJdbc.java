package br.ufla.gcc267.laboratorio.painel.infrastructure;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.ufla.gcc267.laboratorio.painel.domain.PainelRepository;
import br.ufla.gcc267.laboratorio.painel.domain.RecursoNoPainel;
import br.ufla.gcc267.laboratorio.painel.domain.ReservaNoPainel;

/**
 * Guarda o read model no schema painel do PostgreSQL. O WHERE do ON CONFLICT faz o "ultimo evento
 * vence": uma linha so e sobrescrita por um evento mais recente que o que a gerou (ADR 0009).
 */
@Repository
public class PainelRepositoryJdbc implements PainelRepository {

    private static final String CONFIRMADA = "CONFIRMADA";
    private static final String CANCELADA = "CANCELADA";

    private final JdbcClient jdbc;

    public PainelRepositoryJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void gravarRecurso(RecursoNoPainel recurso) {
        jdbc.sql("""
                INSERT INTO painel.recurso (recurso_id, nome, tipo, localizacao, capacidade, estado, atualizado_em)
                VALUES (:id, :nome, :tipo, :localizacao, :capacidade, :estado, :atualizadoEm)
                ON CONFLICT (recurso_id) DO UPDATE SET
                    nome = EXCLUDED.nome, tipo = EXCLUDED.tipo, localizacao = EXCLUDED.localizacao,
                    capacidade = EXCLUDED.capacidade, estado = EXCLUDED.estado, atualizado_em = EXCLUDED.atualizado_em
                WHERE painel.recurso.atualizado_em < EXCLUDED.atualizado_em
                """)
                .param("id", recurso.recursoId())
                .param("nome", recurso.nome())
                .param("tipo", recurso.tipo())
                .param("localizacao", recurso.localizacao())
                .param("capacidade", recurso.capacidade())
                .param("estado", recurso.estado())
                .param("atualizadoEm", recurso.atualizadoEm().atOffset(ZoneOffset.UTC))
                .update();
    }

    @Override
    public void gravarReserva(ReservaNoPainel reserva) {
        jdbc.sql("""
                INSERT INTO painel.reserva (reserva_id, recurso_id, inicio, fim, estado, atualizado_em)
                VALUES (:id, :recursoId, :inicio, :fim, :estado, :atualizadoEm)
                ON CONFLICT (reserva_id) DO UPDATE SET
                    recurso_id = EXCLUDED.recurso_id, inicio = EXCLUDED.inicio, fim = EXCLUDED.fim,
                    estado = EXCLUDED.estado, atualizado_em = EXCLUDED.atualizado_em
                WHERE painel.reserva.atualizado_em < EXCLUDED.atualizado_em
                """)
                .param("id", reserva.reservaId())
                .param("recursoId", reserva.recursoId())
                .param("inicio", reserva.inicio())
                .param("fim", reserva.fim())
                .param("estado", reserva.confirmada() ? CONFIRMADA : CANCELADA)
                .param("atualizadoEm", reserva.atualizadoEm().atOffset(ZoneOffset.UTC))
                .update();
    }

    @Override
    public List<RecursoNoPainel> listarRecursos() {
        return jdbc.sql("SELECT recurso_id, nome, tipo, localizacao, capacidade, estado, atualizado_em"
                + " FROM painel.recurso")
                .query(PainelRepositoryJdbc::lerRecurso)
                .list();
    }

    @Override
    public List<ReservaNoPainel> listarConfirmadasQueTerminamDepoisDe(LocalDateTime agora) {
        return jdbc.sql("SELECT reserva_id, recurso_id, inicio, fim, estado, atualizado_em FROM painel.reserva"
                + " WHERE estado = 'CONFIRMADA' AND fim > :agora")
                .param("agora", agora)
                .query(PainelRepositoryJdbc::lerReserva)
                .list();
    }

    private static RecursoNoPainel lerRecurso(ResultSet linha, int numero) throws SQLException {
        return new RecursoNoPainel(
                linha.getObject("recurso_id", UUID.class),
                linha.getString("nome"),
                linha.getString("tipo"),
                linha.getString("localizacao"),
                linha.getInt("capacidade"),
                linha.getString("estado"),
                linha.getObject("atualizado_em", OffsetDateTime.class).toInstant());
    }

    private static ReservaNoPainel lerReserva(ResultSet linha, int numero) throws SQLException {
        return new ReservaNoPainel(
                linha.getObject("reserva_id", UUID.class),
                linha.getObject("recurso_id", UUID.class),
                linha.getObject("inicio", LocalDateTime.class),
                linha.getObject("fim", LocalDateTime.class),
                CONFIRMADA.equals(linha.getString("estado")),
                linha.getObject("atualizado_em", OffsetDateTime.class).toInstant());
    }
}
