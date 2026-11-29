package br.ufla.gcc267.laboratorio.reserva.application;

import java.util.UUID;

import br.ufla.gcc267.laboratorio.reserva.domain.Perfil;

/**
 * Porta da Reserva para o Catalogo (passo 3 da SPEC 0002). A implementacao consulta o servico de
 * Catalogo por HTTP; o dominio e a aplicacao nao sabem disso (ADR 0006).
 */
public interface ConsultaCatalogo {

    enum Situacao {
        INEXISTENTE,
        RESERVAVEL,
        NAO_RESERVAVEL
    }

    /** Lanca CatalogoIndisponivelException se o Catalogo nao responder (ADR 0007). */
    Situacao consultar(UUID recursoId, Perfil perfil);
}
