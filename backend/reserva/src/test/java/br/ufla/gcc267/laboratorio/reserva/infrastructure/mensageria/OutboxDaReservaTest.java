package br.ufla.gcc267.laboratorio.reserva.infrastructure.mensageria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import br.ufla.gcc267.laboratorio.chassi.correlacao.Correlacao;
import br.ufla.gcc267.laboratorio.reserva.CatalogoSimuladoDeTeste;
import br.ufla.gcc267.laboratorio.reserva.ContainersDeTeste;
import br.ufla.gcc267.laboratorio.reserva.application.ConflitoDeAgendaException;
import br.ufla.gcc267.laboratorio.reserva.application.ReservaService;
import br.ufla.gcc267.laboratorio.reserva.domain.Perfil;
import br.ufla.gcc267.laboratorio.reserva.domain.Reserva;
import br.ufla.gcc267.laboratorio.reserva.infrastructure.ConsultaCatalogoEmMemoria;

/**
 * Do servico ate o broker: a reserva grava o evento no Outbox e o relay o entrega no exchange
 * reserva.eventos, no formato da SPEC 0003. Uma fila so deste teste escuta o exchange.
 */
@SpringBootTest
@Import({ContainersDeTeste.class, CatalogoSimuladoDeTeste.class})
class OutboxDaReservaTest {

    private static final String EXCHANGE = "reserva.eventos";
    private static final String FILA = "teste.outbox-da-reserva";
    private static final Duration ESPERA = Duration.ofSeconds(10);

    @Autowired
    private ReservaService reservas;

    @Autowired
    private ConsultaCatalogoEmMemoria catalogo;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private RabbitTemplate rabbit;

    @Autowired
    private AmqpAdmin admin;

    @Autowired
    private JsonMapper json;

    @BeforeEach
    void escutarOExchange() {
        Queue fila = new Queue(FILA, true);
        admin.declareQueue(fila);
        admin.purgeQueue(FILA, false);
        Binding ligacao = BindingBuilder.bind(fila)
                .to(new TopicExchange(EXCHANGE))
                .with("reserva.#");
        admin.declareBinding(ligacao);
    }

    private static LocalDateTime amanhaAs(int hora) {
        return LocalDate.now(ReservaService.FUSO).plusDays(1).atTime(hora, 0);
    }

    private Reserva reservarBancadaNova(String solicitante) {
        UUID bancada = catalogo.recurso();
        return reservas.solicitar(bancada, solicitante, Perfil.DOCENTE, amanhaAs(14), amanhaAs(16));
    }

    private long eventosNoOutbox(UUID reservaId) {
        return jdbc.sql("SELECT count(*) FROM reserva.outbox WHERE payload ->> 'reservaId' = :id")
                .param("id", reservaId.toString())
                .query(Long.class)
                .single();
    }

    /** Recebe da fila do teste a proxima mensagem da reserva, ignorando as de outros testes. */
    private Message proximaMensagem(UUID reservaId) {
        return await().atMost(ESPERA).until(() -> {
            Message mensagem = rabbit.receive(FILA);
            return mensagem != null && corpo(mensagem).get("reservaId").asString().equals(reservaId.toString())
                    ? mensagem : null;
        }, m -> m != null);
    }

    private JsonNode corpo(Message mensagem) {
        return json.readTree(new String(mensagem.getBody(), StandardCharsets.UTF_8));
    }

    @Test
    void confirmacaoChegaAoBrokerNoFormatoDaSpec() {
        Reserva reserva = reservarBancadaNova(" Prof@ufla.br");

        Message mensagem = proximaMensagem(reserva.getId());

        assertThat(mensagem.getMessageProperties().getType()).isEqualTo("ReservaConfirmada");
        assertThat(mensagem.getMessageProperties().getReceivedRoutingKey()).isEqualTo("reserva.confirmada");
        assertThat(mensagem.getMessageProperties().getContentType()).isEqualTo("application/json");
        JsonNode corpo = corpo(mensagem);
        assertThat(corpo.get("eventoId").asString()).isEqualTo(mensagem.getMessageProperties().getMessageId());
        assertThat(corpo.get("recursoId").asString()).isEqualTo(reserva.getRecursoId().toString());
        assertThat(corpo.get("solicitante").asString()).isEqualTo("prof@ufla.br");
        assertThat(corpo.get("perfil").asString()).isEqualTo("DOCENTE");
        assertThat(corpo.get("inicio").asString()).isEqualTo(amanhaAs(14) + ":00");
        assertThat(corpo.get("fim").asString()).isEqualTo(amanhaAs(16) + ":00");
        assertThat(corpo.get("ocorridoEm").asString()).endsWith("Z");

        await().atMost(ESPERA).until(() -> jdbc.sql(
                "SELECT publicado_em IS NOT NULL FROM reserva.outbox WHERE payload ->> 'reservaId' = :id")
                .param("id", reserva.getId().toString())
                .query(Boolean.class)
                .single());
    }

    @Test
    void correlationIdDaSolicitacaoSegueNaMensagem() {
        AtomicReference<Reserva> reserva = new AtomicReference<>();
        Correlacao.executarCom("solicitacao-123", () -> reserva.set(reservarBancadaNova("prof@ufla.br")));

        assertThat(proximaMensagem(reserva.get().getId()).getMessageProperties().getCorrelationId())
                .isEqualTo("solicitacao-123");
    }

    @Test
    void cancelamentoPublicaReservaCancelada() {
        Reserva reserva = reservarBancadaNova("prof@ufla.br");
        reservas.cancelar(reserva.getId(), "prof@ufla.br");

        assertThat(proximaMensagem(reserva.getId()).getMessageProperties().getType())
                .isEqualTo("ReservaConfirmada");
        Message cancelamento = proximaMensagem(reserva.getId());
        assertThat(cancelamento.getMessageProperties().getType()).isEqualTo("ReservaCancelada");
        assertThat(cancelamento.getMessageProperties().getReceivedRoutingKey()).isEqualTo("reserva.cancelada");
        assertThat(eventosNoOutbox(reserva.getId())).isEqualTo(2);
    }

    @Test
    void solicitacaoRecusadaNaoGravaEvento() {
        Reserva primeira = reservarBancadaNova("prof@ufla.br");
        long antes = jdbc.sql("SELECT count(*) FROM reserva.outbox").query(Long.class).single();

        assertThatThrownBy(() -> reservas.solicitar(
                primeira.getRecursoId(), "outro@ufla.br", Perfil.DOCENTE, amanhaAs(15), amanhaAs(17)))
                .isInstanceOf(ConflitoDeAgendaException.class);

        assertThat(jdbc.sql("SELECT count(*) FROM reserva.outbox").query(Long.class).single()).isEqualTo(antes);
    }
}
