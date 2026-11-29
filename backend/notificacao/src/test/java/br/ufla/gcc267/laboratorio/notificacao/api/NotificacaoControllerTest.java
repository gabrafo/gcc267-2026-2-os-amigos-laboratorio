package br.ufla.gcc267.laboratorio.notificacao.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import br.ufla.gcc267.laboratorio.notificacao.application.NotificacaoService;
import br.ufla.gcc267.laboratorio.notificacao.domain.TipoNotificacao;
import br.ufla.gcc267.laboratorio.notificacao.infrastructure.CanalDeEnvioLog;
import br.ufla.gcc267.laboratorio.notificacao.infrastructure.MensagensProcessadasEmMemoria;
import br.ufla.gcc267.laboratorio.notificacao.infrastructure.NotificacaoRepositoryEmMemoria;

@WebMvcTest(NotificacaoController.class)
@Import({NotificacaoService.class, NotificacaoRepositoryEmMemoria.class, MensagensProcessadasEmMemoria.class,
        CanalDeEnvioLog.class, NotificacaoControllerTest.RelogioFixo.class})
class NotificacaoControllerTest {

    private static final String URL = "/api/notificacoes";

    @TestConfiguration
    static class RelogioFixo {
        @Bean
        Clock relogio() {
            return Clock.fixed(Instant.parse("2026-10-19T13:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private NotificacaoService notificacoes;

    @Test
    void historicoDoDestinatario() {
        notificacoes.notificarSobreReserva(UUID.randomUUID(), TipoNotificacao.RESERVA_CONFIRMADA, "maria@ufla.br",
                UUID.randomUUID(), LocalDateTime.parse("2026-10-20T14:00"), LocalDateTime.parse("2026-10-20T16:00"));

        assertThat(mvc.get().uri(URL + "?destinatario= MARIA@ufla.br"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[0].tipo").isEqualTo("RESERVA_CONFIRMADA");
    }

    @Test
    void semDestinatarioRetorna400() {
        assertThat(mvc.get().uri(URL))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.mensagem").asString().contains("destinatario");
        assertThat(mvc.get().uri(URL + "?destinatario=")).hasStatus(HttpStatus.BAD_REQUEST);
    }
}
