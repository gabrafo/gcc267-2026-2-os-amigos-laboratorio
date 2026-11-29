package br.ufla.gcc267.laboratorio.notificacao.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import br.ufla.gcc267.laboratorio.notificacao.domain.Notificacao;
import br.ufla.gcc267.laboratorio.notificacao.domain.TipoNotificacao;
import br.ufla.gcc267.laboratorio.notificacao.infrastructure.MensagensProcessadasEmMemoria;
import br.ufla.gcc267.laboratorio.notificacao.infrastructure.NotificacaoRepositoryEmMemoria;

class NotificacaoServiceTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-10-19T13:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime INICIO = LocalDateTime.parse("2026-10-20T14:00");
    private static final LocalDateTime FIM = LocalDateTime.parse("2026-10-20T16:00");

    private final List<Notificacao> enviadas = new ArrayList<>();
    private NotificacaoService servico;

    @BeforeEach
    void preparar() {
        enviadas.clear();
        servico = new NotificacaoService(new NotificacaoRepositoryEmMemoria(), new MensagensProcessadasEmMemoria(),
                enviadas::add, RELOGIO);
    }

    @Test
    void enviaEGuardaNoHistorico() {
        UUID reserva = UUID.randomUUID();
        servico.notificarSobreReserva(UUID.randomUUID(), TipoNotificacao.RESERVA_CONFIRMADA, " Joao@ufla.br",
                reserva, INICIO, FIM);

        assertThat(enviadas).singleElement().satisfies(n -> {
            assertThat(n.getReservaId()).isEqualTo(reserva);
            assertThat(n.getEnviadaEm()).isEqualTo(RELOGIO.instant());
        });
        assertThat(servico.historico("JOAO@ufla.br")).hasSize(1);
    }

    @Test
    void mesmaMensagemDuasVezesGeraUmaNotificacao() {
        UUID mensagem = UUID.randomUUID();
        UUID reserva = UUID.randomUUID();

        for (int vez = 0; vez < 2; vez++) {
            servico.notificarSobreReserva(mensagem, TipoNotificacao.RESERVA_CONFIRMADA, "joao@ufla.br", reserva,
                    INICIO, FIM);
        }

        assertThat(enviadas).hasSize(1);
        assertThat(servico.historico("joao@ufla.br")).hasSize(1);
    }

    @Test
    void historicoVemDaMaisRecenteParaAMaisAntiga() {
        NotificacaoRepositoryEmMemoria repositorio = new NotificacaoRepositoryEmMemoria();
        MensagensProcessadasEmMemoria processadas = new MensagensProcessadasEmMemoria();
        NotificacaoService antes = new NotificacaoService(repositorio, processadas, enviadas::add, RELOGIO);
        NotificacaoService depois = new NotificacaoService(repositorio, processadas, enviadas::add,
                Clock.offset(RELOGIO, Duration.ofMinutes(5)));
        UUID reserva = UUID.randomUUID();

        antes.notificarSobreReserva(UUID.randomUUID(), TipoNotificacao.RESERVA_CONFIRMADA, "joao@ufla.br",
                reserva, INICIO, FIM);
        depois.notificarSobreReserva(UUID.randomUUID(), TipoNotificacao.RESERVA_CANCELADA, "joao@ufla.br",
                reserva, INICIO, FIM);

        assertThat(antes.historico("joao@ufla.br"))
                .extracting(Notificacao::getTipo)
                .containsExactly(TipoNotificacao.RESERVA_CANCELADA, TipoNotificacao.RESERVA_CONFIRMADA);
    }
}
