package br.ufla.gcc267.laboratorio.chassi.mensageria;

import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import br.ufla.gcc267.laboratorio.chassi.outbox.NomeDeTabela;

/**
 * Registro das mensagens ja processadas, que torna um consumidor idempotente (ADR 0005). A tabela
 * tem uma coluna mensagem_id (uuid, chave primaria).
 */
public class RegistroDeMensagensProcessadas {

    private final JdbcClient jdbc;
    private final String tabela;

    public RegistroDeMensagensProcessadas(JdbcClient jdbc, String tabela) {
        this.jdbc = jdbc;
        this.tabela = NomeDeTabela.validar(tabela);
    }

    /**
     * Registra a mensagem na transacao corrente e devolve false se ela ja tinha sido registrada. Se
     * duas entregas da mesma mensagem chegarem juntas, a segunda espera a primeira terminar no indice
     * da chave primaria: se a primeira confirmar, a segunda nao insere nada e devolve false.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean registrarSeNova(UUID mensagemId) {
        return jdbc.sql("INSERT INTO " + tabela + " (mensagem_id) VALUES (:id) ON CONFLICT (mensagem_id) DO NOTHING")
                .param("id", mensagemId)
                .update() == 1;
    }
}
