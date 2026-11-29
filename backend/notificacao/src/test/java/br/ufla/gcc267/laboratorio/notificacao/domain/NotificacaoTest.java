package br.ufla.gcc267.laboratorio.notificacao.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class NotificacaoTest {

    private static final UUID RESERVA = UUID.fromString("7f1c2d3e-0000-4000-8000-000000000001");
    private static final LocalDateTime INICIO = LocalDateTime.parse("2026-10-20T14:00");
    private static final LocalDateTime FIM = LocalDateTime.parse("2026-10-20T16:00");
    private static final Instant AGORA = Instant.parse("2026-10-19T13:00:00Z");

    @Test
    void mensagemDeConfirmacaoSegueOModeloDaSpec() {
        Notificacao notificacao = Notificacao.sobreReserva(TipoNotificacao.RESERVA_CONFIRMADA,
                new Destinatario("joao@ufla.br"), RESERVA, INICIO, FIM, AGORA);

        assertThat(notificacao.getMensagem()).isEqualTo(
                "Sua reserva de 20/10/2026, das 14:00 às 16:00, foi confirmada. Reserva: " + RESERVA + ".");
        assertThat(notificacao.getEnviadaEm()).isEqualTo(AGORA);
        assertThat(notificacao.getId()).isNotNull();
    }

    @Test
    void mensagemDeCancelamentoSegueOModeloDaSpec() {
        Notificacao notificacao = Notificacao.sobreReserva(TipoNotificacao.RESERVA_CANCELADA,
                new Destinatario("joao@ufla.br"), RESERVA, INICIO, FIM, AGORA);

        assertThat(notificacao.getMensagem()).isEqualTo(
                "Sua reserva de 20/10/2026, das 14:00 às 16:00, foi cancelada. Reserva: " + RESERVA + ".");
    }

    @Test
    void mensagemDeCancelamentoPorManutencaoSegueOModeloDaSpec0004() {
        Notificacao notificacao = Notificacao.sobreReserva(TipoNotificacao.RESERVA_CANCELADA_POR_MANUTENCAO,
                new Destinatario("joao@ufla.br"), RESERVA, INICIO, FIM, AGORA);

        assertThat(notificacao.getMensagem()).isEqualTo("Sua reserva de 20/10/2026, das 14:00 às 16:00, foi cancelada"
                + " porque o recurso entrou em manutenção. Reserva: " + RESERVA + ".");
    }

    @Test
    void destinatarioIgnoraEspacosECaixa() {
        assertThat(new Destinatario(" JOAO@ufla.br ")).isEqualTo(new Destinatario("joao@ufla.br"));
        assertThatThrownBy(() -> new Destinatario("  ")).isInstanceOf(DadosInvalidosException.class);
    }

    @Test
    void rejeitaDadosAusentes() {
        assertThatThrownBy(() -> Notificacao.sobreReserva(TipoNotificacao.RESERVA_CONFIRMADA,
                new Destinatario("joao@ufla.br"), null, INICIO, FIM, AGORA))
                .isInstanceOf(DadosInvalidosException.class);
    }
}
