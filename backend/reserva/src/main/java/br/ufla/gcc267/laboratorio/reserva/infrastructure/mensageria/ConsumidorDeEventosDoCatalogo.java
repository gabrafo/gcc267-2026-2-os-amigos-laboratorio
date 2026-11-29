package br.ufla.gcc267.laboratorio.reserva.infrastructure.mensageria;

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
import br.ufla.gcc267.laboratorio.reserva.application.ReservaService;

/**
 * Le os eventos do Catalogo no formato da SPEC 0004, com classes proprias da Reserva (ADR 0002).
 * Uma excecao aqui faz o Spring tentar de novo; esgotadas as tentativas, a mensagem vai para a DLQ.
 */
@Component
public class ConsumidorDeEventosDoCatalogo {

    private static final Logger LOG = LoggerFactory.getLogger(ConsumidorDeEventosDoCatalogo.class);

    private final ReservaService reservas;
    private final JsonMapper json;

    public ConsumidorDeEventosDoCatalogo(ReservaService reservas, JsonMapper json) {
        this.reservas = reservas;
        this.json = json;
    }

    /** O campo que a Reserva usa. Os demais sao ignorados, para o contrato poder crescer. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record RecursoRecebido(UUID recursoId) {
    }

    @RabbitListener(queues = MensageriaReservaConfig.FILA)
    public void receber(Message mensagem) {
        // Retoma o correlation-id de quem publicou: o log mostra a operacao inteira (ADR 0006).
        Correlacao.executarCom(mensagem.getMessageProperties().getCorrelationId(), () -> processar(mensagem));
    }

    private void processar(Message mensagem) {
        String tipo = mensagem.getMessageProperties().getType();
        if (!"RecursoEnviadoParaManutencao".equals(tipo)) {
            LOG.warn("Evento de tipo inesperado \"{}\" descartado.", tipo);
            return;
        }
        String mensagemId = mensagem.getMessageProperties().getMessageId();
        if (mensagemId == null) {
            throw new AmqpRejectAndDontRequeueException("Mensagem sem message_id.");
        }
        RecursoRecebido recurso = json.readValue(mensagem.getBody(), RecursoRecebido.class);
        reservas.tratarEnvioParaManutencao(UUID.fromString(mensagemId), recurso.recursoId());
    }
}
