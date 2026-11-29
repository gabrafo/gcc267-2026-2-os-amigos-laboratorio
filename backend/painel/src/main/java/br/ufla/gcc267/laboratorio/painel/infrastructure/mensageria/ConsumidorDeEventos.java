package br.ufla.gcc267.laboratorio.painel.infrastructure.mensageria;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Set;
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
import br.ufla.gcc267.laboratorio.painel.application.PainelService;
import br.ufla.gcc267.laboratorio.painel.domain.RecursoNoPainel;
import br.ufla.gcc267.laboratorio.painel.domain.ReservaNoPainel;

/**
 * Le os eventos do Catalogo e da Reserva no formato das SPECs 0003 e 0004, com classes proprias do
 * Painel (ADR 0002). Uma excecao aqui faz o Spring tentar de novo; esgotadas as tentativas, a mensagem
 * vai para a DLQ.
 */
@Component
public class ConsumidorDeEventos {

    private static final Logger LOG = LoggerFactory.getLogger(ConsumidorDeEventos.class);

    /** Todos os eventos de recurso tem o mesmo corpo, com os dados do recurso depois da mudanca. */
    private static final Set<String> EVENTOS_DE_RECURSO = Set.of("RecursoCadastrado", "RecursoEnviadoParaManutencao",
            "RecursoLiberado", "RecursoBaixado", "ManutencaoRevertida");

    private final PainelService painel;
    private final JsonMapper json;

    public ConsumidorDeEventos(PainelService painel, JsonMapper json) {
        this.painel = painel;
        this.json = json;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RecursoRecebido(UUID recursoId, String nome, String tipo, String localizacao, int capacidade,
            String estado, Instant ocorridoEm) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ReservaRecebida(UUID reservaId, UUID recursoId, LocalDateTime inicio, LocalDateTime fim,
            Instant ocorridoEm) {
    }

    @RabbitListener(queues = MensageriaPainelConfig.FILA)
    public void receber(Message mensagem) {
        // Retoma o correlation-id de quem publicou: o log mostra a operacao inteira (ADR 0006).
        Correlacao.executarCom(mensagem.getMessageProperties().getCorrelationId(), () -> processar(mensagem));
    }

    private void processar(Message mensagem) {
        String tipo = mensagem.getMessageProperties().getType();
        boolean deRecurso = EVENTOS_DE_RECURSO.contains(tipo);
        boolean deReserva = "ReservaConfirmada".equals(tipo) || "ReservaCancelada".equals(tipo);
        if (!deRecurso && !deReserva) {
            LOG.info("Evento \"{}\" não altera o painel; descartado.", tipo);
            return;
        }
        String mensagemId = mensagem.getMessageProperties().getMessageId();
        if (mensagemId == null) {
            throw new AmqpRejectAndDontRequeueException("Mensagem sem message_id.");
        }

        if (deRecurso) {
            RecursoRecebido r = json.readValue(mensagem.getBody(), RecursoRecebido.class);
            painel.aplicarRecurso(UUID.fromString(mensagemId), new RecursoNoPainel(
                    r.recursoId(), r.nome(), r.tipo(), r.localizacao(), r.capacidade(), r.estado(), r.ocorridoEm()));
        } else {
            ReservaRecebida r = json.readValue(mensagem.getBody(), ReservaRecebida.class);
            boolean confirmada = "ReservaConfirmada".equals(tipo);
            painel.aplicarReserva(UUID.fromString(mensagemId), new ReservaNoPainel(
                    r.reservaId(), r.recursoId(), r.inicio(), r.fim(), confirmada, r.ocorridoEm()));
        }
    }
}
