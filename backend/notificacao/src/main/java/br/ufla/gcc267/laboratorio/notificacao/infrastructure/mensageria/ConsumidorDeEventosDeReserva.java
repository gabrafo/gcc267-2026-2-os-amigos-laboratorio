package br.ufla.gcc267.laboratorio.notificacao.infrastructure.mensageria;

import java.time.LocalDateTime;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import tools.jackson.databind.json.JsonMapper;

import br.ufla.gcc267.laboratorio.notificacao.application.NotificacaoService;
import br.ufla.gcc267.laboratorio.notificacao.domain.TipoNotificacao;

/**
 * Le os eventos da Reserva no formato da SPEC 0003, com classes proprias da Notificacao (ADR 0002).
 * Uma excecao aqui faz o Spring tentar de novo; esgotadas as tentativas, a mensagem vai para a DLQ.
 */
@Component
public class ConsumidorDeEventosDeReserva {

    private static final Logger LOG = LoggerFactory.getLogger(ConsumidorDeEventosDeReserva.class);

    private final NotificacaoService notificacoes;
    private final JsonMapper json;

    public ConsumidorDeEventosDeReserva(NotificacaoService notificacoes, JsonMapper json) {
        this.notificacoes = notificacoes;
        this.json = json;
    }

    /** Os campos que a Notificacao usa. Os demais sao ignorados, para o contrato poder crescer. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record EventoDeReservaRecebido(UUID reservaId, String solicitante, LocalDateTime inicio, LocalDateTime fim) {
    }

    @RabbitListener(queues = MensageriaNotificacaoConfig.FILA)
    public void receber(Message mensagem) {
        String tipo = mensagem.getMessageProperties().getType();
        TipoNotificacao tipoNotificacao = switch (tipo == null ? "" : tipo) {
            case "ReservaConfirmada" -> TipoNotificacao.RESERVA_CONFIRMADA;
            case "ReservaCancelada" -> TipoNotificacao.RESERVA_CANCELADA;
            default -> null;
        };
        if (tipoNotificacao == null) {
            LOG.warn("Evento de tipo desconhecido \"{}\" descartado.", tipo);
            return;
        }
        String mensagemId = mensagem.getMessageProperties().getMessageId();
        if (mensagemId == null) {
            throw new AmqpRejectAndDontRequeueException("Mensagem sem message_id.");
        }

        EventoDeReservaRecebido evento = json.readValue(mensagem.getBody(), EventoDeReservaRecebido.class);
        notificacoes.notificarSobreReserva(UUID.fromString(mensagemId), tipoNotificacao, evento.solicitante(),
                evento.reservaId(), evento.inicio(), evento.fim());
    }
}
