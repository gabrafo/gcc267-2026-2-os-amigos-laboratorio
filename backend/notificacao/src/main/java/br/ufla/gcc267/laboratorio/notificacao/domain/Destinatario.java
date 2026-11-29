package br.ufla.gcc267.laboratorio.notificacao.domain;

import java.util.Locale;

/**
 * Quem recebe a notificacao (e-mail ou matricula), sem espacos nas pontas e em minusculas, com a
 * mesma regra do solicitante da Reserva (SPEC 0003). E um modelo proprio da Notificacao.
 */
public record Destinatario(String endereco) {

    private static final int MAX = 100;

    public Destinatario {
        endereco = endereco == null ? "" : endereco.strip().toLowerCase(Locale.ROOT);
        if (endereco.isEmpty() || endereco.length() > MAX) {
            throw new DadosInvalidosException("O destinatário é obrigatório (até 100 caracteres).");
        }
    }
}
