package br.ufla.gcc267.laboratorio.chassi.outbox;

import java.util.regex.Pattern;

/**
 * O nome da tabela vem da configuracao e entra direto no SQL, por isso so aceita o formato
 * schema.tabela, com letras minusculas e sublinhado.
 */
public final class NomeDeTabela {

    private static final Pattern FORMATO = Pattern.compile("[a-z_]+\\.[a-z_]+");

    private NomeDeTabela() {
    }

    public static String validar(String tabela) {
        if (tabela == null || !FORMATO.matcher(tabela).matches()) {
            throw new IllegalArgumentException("Nome de tabela inválido: \"" + tabela + "\". Use schema.tabela.");
        }
        return tabela;
    }
}
