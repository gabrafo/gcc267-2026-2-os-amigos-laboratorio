package br.ufla.gcc267.laboratorio.notificacao.application;

import java.util.UUID;

/** Registro das mensagens ja processadas, que torna o consumidor idempotente (ADR 0005). */
public interface MensagensProcessadas {

    /**
     * Registra a mensagem na transacao corrente. Devolve false se ela ja tinha sido registrada, e
     * nesse caso nada mais deve ser feito.
     */
    boolean registrarSeNova(UUID mensagemId);
}
