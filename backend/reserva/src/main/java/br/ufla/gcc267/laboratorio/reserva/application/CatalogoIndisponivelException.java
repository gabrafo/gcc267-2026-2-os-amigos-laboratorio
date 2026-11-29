package br.ufla.gcc267.laboratorio.reserva.application;

/** O Catalogo nao respondeu a tempo ou esta fora do ar; a solicitacao e recusada (ADR 0007). */
public class CatalogoIndisponivelException extends RuntimeException {

    public CatalogoIndisponivelException(Throwable causa) {
        super("O catálogo está indisponível no momento. Tente novamente em instantes.", causa);
    }
}
