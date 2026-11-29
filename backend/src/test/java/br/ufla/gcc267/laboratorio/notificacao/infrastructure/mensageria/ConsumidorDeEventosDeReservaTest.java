package br.ufla.gcc267.laboratorio.notificacao.infrastructure.mensageria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import br.ufla.gcc267.laboratorio.ContainersDeTeste;
import br.ufla.gcc267.laboratorio.catalogo.application.CatalogoService;
import br.ufla.gcc267.laboratorio.catalogo.domain.TipoRecurso;
import br.ufla.gcc267.laboratorio.notificacao.application.NotificacaoService;
import br.ufla.gcc267.laboratorio.notificacao.domain.Notificacao;
import br.ufla.gcc267.laboratorio.notificacao.domain.TipoNotificacao;
import br.ufla.gcc267.laboratorio.reserva.application.ReservaService;
import br.ufla.gcc267.laboratorio.reserva.domain.Perfil;
import br.ufla.gcc267.laboratorio.reserva.domain.Reserva;

/**
 * Notificacao com PostgreSQL e RabbitMQ de verdade (SPEC 0003). Cada teste usa um destinatario
 * proprio. Como a fila tem um so consumidor, as mensagens sao processadas na ordem de envio: quando a
 * ultima mensagem de um teste aparece no historico, as anteriores ja foram processadas.
 */
@SpringBootTest
@Import(ContainersDeTeste.class)
class ConsumidorDeEventosDeReservaTest {

    private static final Duration ESPERA = Duration.ofSeconds(15);

    @Autowired
    private ReservaService reservas;

    @Autowired
    private CatalogoService catalogo;

    @Autowired
    private NotificacaoService notificacoes;

    @Autowired
    private RabbitTemplate rabbit;

    private static String destinatarioNovo() {
        return "pessoa-" + UUID.randomUUID() + "@ufla.br";
    }

    private static Message evento(UUID mensagemId, String tipo, UUID reservaId, String solicitante) {
        String corpo = """
                {"eventoId": "%s", "reservaId": "%s", "recursoId": "%s", "solicitante": "%s",
                 "perfil": "DOCENTE", "inicio": "2026-10-20T14:00:00", "fim": "2026-10-20T16:00:00",
                 "ocorridoEm": "2026-10-19T13:00:00Z", "campoNovo": 1}
                """.formatted(mensagemId, reservaId, UUID.randomUUID(), solicitante);
        return mensagem(mensagemId, tipo, corpo);
    }

    private static Message mensagem(UUID mensagemId, String tipo, String corpo) {
        return MessageBuilder.withBody(corpo.getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setMessageId(mensagemId.toString())
                .setType(tipo)
                .build();
    }

    private void publicar(Message mensagem) {
        rabbit.send(MensageriaNotificacaoConfig.EXCHANGE_DA_RESERVA, "reserva.teste", mensagem);
    }

    private List<Notificacao> esperarHistorico(String destinatario, int quantidade) {
        return await().atMost(ESPERA).until(() -> notificacoes.historico(destinatario), h -> h.size() >= quantidade);
    }

    @Test
    void reservaConfirmadaViraNotificacao() {
        String solicitante = destinatarioNovo();
        UUID bancada = catalogo.cadastrar("Bancada " + UUID.randomUUID(), TipoRecurso.BANCADA, "DCC", 2).getId();
        LocalDateTime inicio = LocalDate.now(ReservaService.FUSO).plusDays(1).atTime(14, 0);
        Reserva reserva = reservas.solicitar(bancada, solicitante, Perfil.DOCENTE, inicio, inicio.plusHours(2));

        Notificacao notificacao = esperarHistorico(solicitante, 1).getFirst();

        assertThat(notificacao.getTipo()).isEqualTo(TipoNotificacao.RESERVA_CONFIRMADA);
        assertThat(notificacao.getReservaId()).isEqualTo(reserva.getId());
        assertThat(notificacao.getMensagem()).contains("das 14:00 às 16:00, foi confirmada");
    }

    @Test
    void mensagemDuplicadaGeraUmaSoNotificacao() {
        String destinatario = destinatarioNovo();
        UUID repetida = UUID.randomUUID();
        UUID reserva = UUID.randomUUID();

        publicar(evento(repetida, "ReservaConfirmada", reserva, destinatario));
        publicar(evento(repetida, "ReservaConfirmada", reserva, destinatario));
        publicar(evento(UUID.randomUUID(), "ReservaCancelada", reserva, destinatario));

        assertThat(esperarHistorico(destinatario, 2))
                .extracting(Notificacao::getTipo)
                .containsExactly(TipoNotificacao.RESERVA_CANCELADA, TipoNotificacao.RESERVA_CONFIRMADA);
    }

    @Test
    void tipoDesconhecidoEDescartado() {
        String destinatario = destinatarioNovo();

        publicar(evento(UUID.randomUUID(), "ReservaRemarcada", UUID.randomUUID(), destinatario));
        publicar(evento(UUID.randomUUID(), "ReservaConfirmada", UUID.randomUUID(), destinatario));

        assertThat(esperarHistorico(destinatario, 1))
                .extracting(Notificacao::getTipo)
                .containsExactly(TipoNotificacao.RESERVA_CONFIRMADA);
    }

    @Test
    void mensagemIlegivelVaiParaADeadLetterQueue() {
        UUID ilegivel = UUID.randomUUID();

        publicar(mensagem(ilegivel, "ReservaConfirmada", "isto nao e json"));

        Message morta = await().atMost(ESPERA).until(() -> {
            Message recebida = rabbit.receive(MensageriaNotificacaoConfig.FILA_DE_MORTAS);
            return recebida != null && ilegivel.toString().equals(recebida.getMessageProperties().getMessageId())
                    ? recebida : null;
        }, m -> m != null);
        assertThat(new String(morta.getBody(), StandardCharsets.UTF_8)).isEqualTo("isto nao e json");
    }
}
