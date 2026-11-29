package br.ufla.gcc267.laboratorio.notificacao.infrastructure;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.ufla.gcc267.laboratorio.notificacao.domain.Destinatario;
import br.ufla.gcc267.laboratorio.notificacao.domain.Notificacao;
import br.ufla.gcc267.laboratorio.notificacao.domain.NotificacaoRepository;
import br.ufla.gcc267.laboratorio.notificacao.domain.TipoNotificacao;

/** Guarda as notificacoes no schema notificacao do PostgreSQL (ADR 0004). */
@Repository
public class NotificacaoRepositoryJdbc implements NotificacaoRepository {

    private final JdbcClient jdbc;

    public NotificacaoRepositoryJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void salvar(Notificacao notificacao) {
        jdbc.sql("""
                INSERT INTO notificacao.notificacao (id, destinatario, tipo, mensagem, reserva_id, enviada_em)
                VALUES (:id, :destinatario, :tipo, :mensagem, :reservaId, :enviadaEm)
                """)
                .param("id", notificacao.getId())
                .param("destinatario", notificacao.getDestinatario().endereco())
                .param("tipo", notificacao.getTipo().name())
                .param("mensagem", notificacao.getMensagem())
                .param("reservaId", notificacao.getReservaId())
                .param("enviadaEm", notificacao.getEnviadaEm().atOffset(ZoneOffset.UTC))
                .update();
    }

    @Override
    public List<Notificacao> listarPorDestinatario(Destinatario destinatario) {
        return jdbc.sql("""
                SELECT id, destinatario, tipo, mensagem, reserva_id, enviada_em
                FROM notificacao.notificacao
                WHERE destinatario = :destinatario
                ORDER BY enviada_em DESC, id
                """)
                .param("destinatario", destinatario.endereco())
                .query(NotificacaoRepositoryJdbc::ler)
                .list();
    }

    private static Notificacao ler(ResultSet linha, int numero) throws SQLException {
        return Notificacao.reconstituir(
                linha.getObject("id", UUID.class),
                new Destinatario(linha.getString("destinatario")),
                TipoNotificacao.valueOf(linha.getString("tipo")),
                linha.getString("mensagem"),
                linha.getObject("reserva_id", UUID.class),
                linha.getObject("enviada_em", OffsetDateTime.class).toInstant());
    }
}
