package br.ufla.gcc267.laboratorio.notificacao.domain;

public class DadosInvalidosException extends RuntimeException {

    public DadosInvalidosException(String mensagem) {
        super(mensagem);
    }
}
