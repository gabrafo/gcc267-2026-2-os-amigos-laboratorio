package br.ufla.gcc267.laboratorio.notificacao.domain;

import java.util.List;

public interface NotificacaoRepository {

    void salvar(Notificacao notificacao);

    /** Notificacoes do destinatario, da mais recente para a mais antiga. */
    List<Notificacao> listarPorDestinatario(Destinatario destinatario);
}
