package br.ufla.gcc267.laboratorio.painel.infrastructure.mensageria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import br.ufla.gcc267.laboratorio.painel.ContainersDeTeste;
import br.ufla.gcc267.laboratorio.painel.application.PainelService;
import br.ufla.gcc267.laboratorio.painel.domain.OcupacaoDoRecurso;

/**
 * O read model alimentado pelo RabbitMQ de verdade (SPEC 0005). O relogio e fixo em segunda,
 * 19/10/2026, 10:00 no campus, e as reservas sao do dia seguinte. Como a fila tem um so consumidor,
 * as mensagens sao processadas na ordem de envio: cada teste termina esperando a ultima que enviou.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ContainersDeTeste.class, ConsumidorDeEventosTest.RelogioFixo.class})
class ConsumidorDeEventosTest {

    private static final Duration ESPERA = Duration.ofSeconds(15);

    @TestConfiguration(proxyBeanMethods = false)
    static class RelogioFixo {
        @Bean
        @Primary
        Clock relogioFixo() {
            return Clock.fixed(Instant.parse("2026-10-19T13:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired
    private RabbitTemplate rabbit;

    @Autowired
    private PainelService painel;

    @Autowired
    private MockMvcTester mvc;

    private static Message mensagem(String tipo, String corpo) {
        return MessageBuilder.withBody(corpo.getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setMessageId(UUID.randomUUID().toString())
                .setType(tipo)
                .build();
    }

    private void recurso(String tipo, UUID id, String nome, String estado, String ocorridoEm) {
        String corpo = """
                {"eventoId": "%s", "recursoId": "%s", "nome": "%s", "tipo": "LABORATORIO",
                 "localizacao": "DCC", "capacidade": 30, "estado": "%s", "ocorridoEm": "%s"}
                """.formatted(UUID.randomUUID(), id, nome, estado, ocorridoEm);
        rabbit.send(MensageriaPainelConfig.EXCHANGE_DO_CATALOGO, "catalogo.qualquer", mensagem(tipo, corpo));
    }

    private void reserva(String tipo, UUID reserva, UUID recurso, String inicio, String fim, String ocorridoEm) {
        String corpo = """
                {"eventoId": "%s", "reservaId": "%s", "recursoId": "%s", "solicitante": "a@ufla.br",
                 "perfil": "DOCENTE", "inicio": "%s", "fim": "%s", "ocorridoEm": "%s"}
                """.formatted(UUID.randomUUID(), reserva, recurso, inicio, fim, ocorridoEm);
        String routingKey = "ReservaConfirmada".equals(tipo) ? "reserva.confirmada" : "reserva.cancelada";
        rabbit.send(MensageriaPainelConfig.EXCHANGE_DA_RESERVA, routingKey, mensagem(tipo, corpo));
    }

    private Optional<OcupacaoDoRecurso> ocupacaoDe(UUID recurso) {
        return painel.ocupacao().stream().filter(o -> o.recursoId().equals(recurso)).findFirst();
    }

    @Test
    void reservasConfirmadasECanceladasViramOcupacao() {
        UUID lab = UUID.randomUUID();
        UUID primeira = UUID.randomUUID();
        recurso("RecursoCadastrado", lab, "Lab " + lab, "DISPONIVEL", "2026-10-19T12:00:00Z");
        reserva("ReservaConfirmada", primeira, lab, "2026-10-20T14:00:00", "2026-10-20T16:00:00",
                "2026-10-19T12:01:00Z");
        reserva("ReservaConfirmada", UUID.randomUUID(), lab, "2026-10-20T08:00:00", "2026-10-20T10:00:00",
                "2026-10-19T12:02:00Z");

        await().atMost(ESPERA).until(() -> ocupacaoDe(lab).map(OcupacaoDoRecurso::reservasFuturas).orElse(0) == 2);
        assertThat(ocupacaoDe(lab).orElseThrow().horasReservadasNos7Dias()).isEqualTo(4.0);

        reserva("ReservaCancelada", primeira, lab, "2026-10-20T14:00:00", "2026-10-20T16:00:00",
                "2026-10-19T12:03:00Z");
        recurso("RecursoEnviadoParaManutencao", lab, "Lab " + lab, "EM_MANUTENCAO", "2026-10-19T12:04:00Z");

        await().atMost(ESPERA).until(() -> "EM_MANUTENCAO".equals(ocupacaoDe(lab).orElseThrow().estado()));
        OcupacaoDoRecurso ocupacao = ocupacaoDe(lab).orElseThrow();
        assertThat(ocupacao.reservasFuturas()).isEqualTo(1);
        assertThat(ocupacao.horasReservadasNos7Dias()).isEqualTo(2.0);
    }

    @Test
    void eventoMaisAntigoQueOAplicadoEIgnorado() {
        UUID lab = UUID.randomUUID();
        UUID reservaId = UUID.randomUUID();
        recurso("RecursoCadastrado", lab, "Lab " + lab, "DISPONIVEL", "2026-10-19T12:00:00Z");
        reserva("ReservaCancelada", reservaId, lab, "2026-10-20T14:00:00", "2026-10-20T16:00:00",
                "2026-10-19T12:05:00Z");
        reserva("ReservaConfirmada", reservaId, lab, "2026-10-20T14:00:00", "2026-10-20T16:00:00",
                "2026-10-19T12:01:00Z");
        recurso("RecursoLiberado", lab, "Lab antigo", "DISPONIVEL", "2026-10-19T11:00:00Z");
        recurso("RecursoEnviadoParaManutencao", lab, "Lab " + lab, "EM_MANUTENCAO", "2026-10-19T12:06:00Z");

        await().atMost(ESPERA).until(() -> ocupacaoDe(lab).map(o -> "EM_MANUTENCAO".equals(o.estado())).orElse(false));
        OcupacaoDoRecurso ocupacao = ocupacaoDe(lab).orElseThrow();
        assertThat(ocupacao.reservasFuturas()).as("a confirmacao mais antiga nao reverte o cancelamento").isZero();
        assertThat(ocupacao.nome()).isEqualTo("Lab " + lab);
    }

    @Test
    void consultaPelaApiNoFormatoDaSpec() {
        UUID lab = UUID.randomUUID();
        recurso("RecursoCadastrado", lab, "AAA Lab " + lab, "DISPONIVEL", "2026-10-19T12:00:00Z");
        reserva("ReservaConfirmada", UUID.randomUUID(), lab, "2026-10-20T14:00:00", "2026-10-20T16:30:00",
                "2026-10-19T12:01:00Z");
        await().atMost(ESPERA).until(() -> ocupacaoDe(lab).map(OcupacaoDoRecurso::reservasFuturas).orElse(0) == 1);

        assertThat(mvc.get().uri("/api/painel/ocupacao"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[?(@.recursoId == '" + lab + "')]")
                .asArray()
                .singleElement()
                .satisfies(item -> assertThat(item.toString())
                        .contains("proximaReserva={inicio=2026-10-20T14:00:00, fim=2026-10-20T16:30:00}")
                        .contains("horasReservadasNos7Dias=2.5")
                        .contains("estado=DISPONIVEL"));
    }
}
