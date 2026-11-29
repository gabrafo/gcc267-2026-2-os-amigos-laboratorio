package br.ufla.gcc267.laboratorio.notificacao.infrastructure;

import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.ufla.gcc267.laboratorio.notificacao.application.MensagensProcessadas;

@Repository
public class MensagensProcessadasJdbc implements MensagensProcessadas {

    private final JdbcClient jdbc;

    public MensagensProcessadasJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Se duas entregas da mesma mensagem chegarem juntas, a segunda espera a primeira terminar no
     * indice da chave primaria: se a primeira confirmar, a segunda nao insere nada e devolve false.
     */
    @Override
    public boolean registrarSeNova(UUID mensagemId) {
        return jdbc.sql("""
                INSERT INTO notificacao.mensagem_processada (mensagem_id) VALUES (:id)
                ON CONFLICT (mensagem_id) DO NOTHING
                """)
                .param("id", mensagemId)
                .update() == 1;
    }
}
