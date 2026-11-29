package br.ufla.gcc267.laboratorio.notificacao.api;

import java.time.Instant;
import java.util.UUID;

import br.ufla.gcc267.laboratorio.notificacao.domain.Notificacao;
import br.ufla.gcc267.laboratorio.notificacao.domain.TipoNotificacao;

public record NotificacaoResponse(
        UUID id, String destinatario, TipoNotificacao tipo, String mensagem, UUID reservaId, Instant enviadaEm) {

    public static NotificacaoResponse de(Notificacao notificacao) {
        return new NotificacaoResponse(
                notificacao.getId(),
                notificacao.getDestinatario().endereco(),
                notificacao.getTipo(),
                notificacao.getMensagem(),
                notificacao.getReservaId(),
                notificacao.getEnviadaEm());
    }
}
