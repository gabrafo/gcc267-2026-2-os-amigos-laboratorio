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

import br.ufla.gcc267.laboratorio.chassi.correlacao.Correlacao;
import br.ufla.gcc267.laboratorio.notificacao.application.NotificacaoService;
import br.ufla.gcc267.laboratorio.notificacao.domain.TipoNotificacao;

/**
 * Le os eventos da Reserva no formato das SPECs 0003 e 0004, com classes proprias da Notificacao
 * (ADR 0002).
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
    record EventoDeReservaRecebido(
            UUID reservaId, String solicitante, LocalDateTime inicio, LocalDateTime fim, String motivo) {
    }

    @RabbitListener(queues = MensageriaNotificacaoConfig.FILA)
    public void receber(Message mensagem) {
        // Retoma o correlation-id de quem publicou: o log mostra a operacao inteira (ADR 0006).
        Correlacao.executarCom(mensagem.getMessageProperties().getCorrelationId(), () -> processar(mensagem));
    }

    private void processar(Message mensagem) {
        String tipo = mensagem.getMessageProperties().getType();
        if (!"ReservaConfirmada".equals(tipo) && !"ReservaCancelada".equals(tipo)) {
            LOG.info("Evento \"{}\" não gera notificação; descartado.", tipo);
            return;
        }
        String mensagemId = mensagem.getMessageProperties().getMessageId();
        if (mensagemId == null) {
            throw new AmqpRejectAndDontRequeueException("Mensagem sem message_id.");
        }

        EventoDeReservaRecebido evento = json.readValue(mensagem.getBody(), EventoDeReservaRecebido.class);
        TipoNotificacao tipoNotificacao;
        if ("ReservaConfirmada".equals(tipo)) {
            tipoNotificacao = TipoNotificacao.RESERVA_CONFIRMADA;
        } else if ("MANUTENCAO".equals(evento.motivo())) {
            tipoNotificacao = TipoNotificacao.RESERVA_CANCELADA_POR_MANUTENCAO;
        } else {
            // Sem motivo (eventos anteriores a SPEC 0004) ou cancelada pelo proprio solicitante.
            tipoNotificacao = TipoNotificacao.RESERVA_CANCELADA;
        }
        notificacoes.notificarSobreReserva(UUID.fromString(mensagemId), tipoNotificacao, evento.solicitante(),
                evento.reservaId(), evento.inicio(), evento.fim());
    }
}
