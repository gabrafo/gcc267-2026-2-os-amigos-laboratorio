package br.ufla.gcc267.laboratorio.catalogo.infrastructure.mensageria;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import tools.jackson.databind.json.JsonMapper;

import br.ufla.gcc267.laboratorio.catalogo.application.CatalogoService;
import br.ufla.gcc267.laboratorio.chassi.correlacao.Correlacao;

/**
 * Le os eventos da Reserva no formato da SPEC 0004, com classes proprias do Catalogo (ADR 0002).
 * Uma excecao aqui faz o Spring tentar de novo; esgotadas as tentativas, a mensagem vai para a DLQ.
 */
@Component
public class ConsumidorDeEventosDaReserva {

    private static final Logger LOG = LoggerFactory.getLogger(ConsumidorDeEventosDaReserva.class);

    private final CatalogoService catalogo;
    private final JsonMapper json;

    public ConsumidorDeEventosDaReserva(CatalogoService catalogo, JsonMapper json) {
        this.catalogo = catalogo;
        this.json = json;
    }

    /** O campo que o Catalogo usa. Os demais sao ignorados, para o contrato poder crescer. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record ManutencaoRecusadaRecebida(UUID recursoId) {
    }

    @RabbitListener(queues = MensageriaCatalogoConfig.FILA)
    public void receber(Message mensagem) {
        // Retoma o correlation-id de quem publicou: o log mostra a operacao inteira (ADR 0006).
        Correlacao.executarCom(mensagem.getMessageProperties().getCorrelationId(), () -> processar(mensagem));
    }

    private void processar(Message mensagem) {
        String tipo = mensagem.getMessageProperties().getType();
        if (!"ManutencaoRecusada".equals(tipo)) {
            LOG.warn("Evento de tipo inesperado \"{}\" descartado.", tipo);
            return;
        }
        String mensagemId = mensagem.getMessageProperties().getMessageId();
        if (mensagemId == null) {
            throw new AmqpRejectAndDontRequeueException("Mensagem sem message_id.");
        }
        ManutencaoRecusadaRecebida recusa = json.readValue(mensagem.getBody(), ManutencaoRecusadaRecebida.class);
        catalogo.reverterManutencao(UUID.fromString(mensagemId), recusa.recursoId());
    }
}
