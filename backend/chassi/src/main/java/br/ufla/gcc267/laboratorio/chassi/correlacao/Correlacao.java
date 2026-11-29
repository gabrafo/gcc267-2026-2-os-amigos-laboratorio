package br.ufla.gcc267.laboratorio.chassi.correlacao;

import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.MDC;

/**
 * O correlation-id da operacao em andamento (ADR 0006). Fica no MDC do log, de onde sai em toda linha
 * de log, nas chamadas HTTP, no Outbox e nas mensagens publicadas.
 */
public final class Correlacao {

    /** Cabecalho HTTP. */
    public static final String CABECALHO = "X-Correlation-Id";

    /** Chave no MDC, usada no padrao de log dos servicos: %X{correlationId}. */
    public static final String CHAVE_NO_LOG = "correlationId";

    /** Aceita o que o gateway gera (hexadecimal) e UUIDs; o resto e trocado por um identificador novo. */
    private static final Pattern FORMATO = Pattern.compile("[A-Za-z0-9-]{1,64}");

    private Correlacao() {
    }

    /** O identificador da operacao em andamento, ou null fora de uma. */
    public static String atual() {
        return MDC.get(CHAVE_NO_LOG);
    }

    /** O identificador recebido, se for valido; senao, um novo. */
    public static String validarOuGerar(String recebido) {
        return recebido != null && FORMATO.matcher(recebido).matches() ? recebido : UUID.randomUUID().toString();
    }

    /** Executa a acao com o identificador no MDC, e depois devolve o MDC como estava. */
    public static void executarCom(String recebido, Runnable acao) {
        String anterior = atual();
        MDC.put(CHAVE_NO_LOG, validarOuGerar(recebido));
        try {
            acao.run();
        } finally {
            if (anterior == null) {
                MDC.remove(CHAVE_NO_LOG);
            } else {
                MDC.put(CHAVE_NO_LOG, anterior);
            }
        }
    }
}
