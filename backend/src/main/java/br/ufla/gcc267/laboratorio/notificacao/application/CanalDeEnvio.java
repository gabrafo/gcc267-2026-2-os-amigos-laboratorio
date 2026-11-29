package br.ufla.gcc267.laboratorio.notificacao.application;

import br.ufla.gcc267.laboratorio.notificacao.domain.Notificacao;

/** Porta de saida que entrega a notificacao ao destinatario. Lanca excecao se nao conseguir. */
public interface CanalDeEnvio {

    void enviar(Notificacao notificacao);
}
