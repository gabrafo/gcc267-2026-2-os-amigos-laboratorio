package br.ufla.gcc267.laboratorio.notificacao.api;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import br.ufla.gcc267.laboratorio.notificacao.domain.DadosInvalidosException;

/** Converte os erros da Notificacao nas respostas HTTP definidas na SPEC 0003. */
@RestControllerAdvice(assignableTypes = NotificacaoController.class)
public class NotificacaoExceptionHandler {

    @ExceptionHandler(DadosInvalidosException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErroResponse dadosInvalidos(DadosInvalidosException erro) {
        return new ErroResponse(erro.getMessage());
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErroResponse parametroAusente(MissingServletRequestParameterException erro) {
        return new ErroResponse("O parâmetro \"" + erro.getParameterName() + "\" é obrigatório.");
    }
}
