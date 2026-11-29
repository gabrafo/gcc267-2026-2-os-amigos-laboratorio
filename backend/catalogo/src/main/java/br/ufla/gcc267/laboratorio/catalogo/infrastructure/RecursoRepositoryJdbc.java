package br.ufla.gcc267.laboratorio.catalogo.infrastructure;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.ufla.gcc267.laboratorio.catalogo.application.NomeDuplicadoException;
import br.ufla.gcc267.laboratorio.catalogo.domain.EstadoOperacional;
import br.ufla.gcc267.laboratorio.catalogo.domain.Recurso;
import br.ufla.gcc267.laboratorio.catalogo.domain.RecursoRepository;
import br.ufla.gcc267.laboratorio.catalogo.domain.TipoRecurso;

/** Guarda os recursos no schema catalogo do PostgreSQL (ADR 0004). */
@Repository
public class RecursoRepositoryJdbc implements RecursoRepository {

    // A ordem fica no Java, e nao no ORDER BY, para nao depender da collation configurada no banco.
    private static final Collator ORDEM_ALFABETICA = Collator.getInstance(Locale.of("pt", "BR"));

    private static final String COLUNAS = "id, nome, tipo, localizacao, capacidade, estado";

    private final JdbcClient jdbc;

    public RecursoRepositoryJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void salvar(Recurso recurso) {
        try {
            jdbc.sql("""
                    INSERT INTO catalogo.recurso (id, nome, tipo, localizacao, capacidade, estado)
                    VALUES (:id, :nome, :tipo, :localizacao, :capacidade, :estado)
                    ON CONFLICT (id) DO UPDATE SET estado = EXCLUDED.estado
                    """)
                    .param("id", recurso.getId())
                    .param("nome", recurso.getNome())
                    .param("tipo", recurso.getTipo().name())
                    .param("localizacao", recurso.getLocalizacao())
                    .param("capacidade", recurso.getCapacidade())
                    .param("estado", recurso.getEstado().name())
                    .update();
        } catch (DuplicateKeyException e) {
            // Outro cadastro com o mesmo nome passou pela verificacao do servico ao mesmo tempo.
            throw new NomeDuplicadoException(recurso.getNome());
        }
    }

    @Override
    public Optional<Recurso> buscarPorId(UUID id) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM catalogo.recurso WHERE id = :id")
                .param("id", id)
                .query(RecursoRepositoryJdbc::ler)
                .optional();
    }

    @Override
    public Optional<Recurso> buscarPorIdParaAlterar(UUID id) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM catalogo.recurso WHERE id = :id FOR UPDATE")
                .param("id", id)
                .query(RecursoRepositoryJdbc::ler)
                .optional();
    }

    @Override
    public List<Recurso> listarTodos() {
        List<Recurso> lista = new ArrayList<>(
                jdbc.sql("SELECT " + COLUNAS + " FROM catalogo.recurso").query(RecursoRepositoryJdbc::ler).list());
        lista.sort(Comparator.comparing(Recurso::getNome, ORDEM_ALFABETICA));
        return lista;
    }

    @Override
    public boolean existeComNome(String nome) {
        String nomeLimpo = nome == null ? "" : nome.strip();
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM catalogo.recurso WHERE lower(nome) = lower(:nome))")
                .param("nome", nomeLimpo)
                .query(Boolean.class)
                .single();
    }

    private static Recurso ler(ResultSet linha, int numero) throws SQLException {
        return Recurso.reconstituir(
                linha.getObject("id", UUID.class),
                linha.getString("nome"),
                TipoRecurso.valueOf(linha.getString("tipo")),
                linha.getString("localizacao"),
                linha.getInt("capacidade"),
                EstadoOperacional.valueOf(linha.getString("estado")));
    }
}
