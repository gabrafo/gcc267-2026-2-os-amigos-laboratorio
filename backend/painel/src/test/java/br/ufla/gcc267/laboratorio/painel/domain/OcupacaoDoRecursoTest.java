package br.ufla.gcc267.laboratorio.painel.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class OcupacaoDoRecursoTest {

    private static final LocalDateTime AGORA = LocalDateTime.parse("2026-10-19T10:00");
    private static final Instant QUANDO = Instant.parse("2026-10-19T13:00:00Z");
    private static final RecursoNoPainel LAB = new RecursoNoPainel(
            UUID.randomUUID(), "Lab Redes", "LABORATORIO", "DCC", 30, "DISPONIVEL", QUANDO);

    private static ReservaNoPainel reserva(String inicio, String fim, boolean confirmada) {
        return new ReservaNoPainel(UUID.randomUUID(), LAB.recursoId(), LocalDateTime.parse(inicio),
                LocalDateTime.parse(fim), confirmada, QUANDO);
    }

    @Test
    void contaSoAsConfirmadasDoRecursoQueAindaNaoTerminaram() {
        ReservaNoPainel emUso = reserva("2026-10-19T09:00", "2026-10-19T11:00", true);
        List<ReservaNoPainel> reservas = List.of(
                reserva("2026-10-19T07:00", "2026-10-19T08:00", true),
                reserva("2026-10-20T14:00", "2026-10-20T16:00", false),
                reserva("2026-10-20T14:00", "2026-10-20T16:00", true),
                emUso,
                new ReservaNoPainel(UUID.randomUUID(), UUID.randomUUID(), LocalDateTime.parse("2026-10-20T08:00"),
                        LocalDateTime.parse("2026-10-20T09:00"), true, QUANDO));

        OcupacaoDoRecurso ocupacao = OcupacaoDoRecurso.calcular(LAB, reservas, AGORA);

        assertThat(ocupacao.reservasFuturas()).isEqualTo(2);
        assertThat(ocupacao.proximaReserva()).contains(emUso);
    }

    @Test
    void horasNos7DiasSomamAsQueComecamAPartirDeAgora() {
        List<ReservaNoPainel> reservas = List.of(
                reserva("2026-10-19T09:00", "2026-10-19T11:00", true),
                reserva("2026-10-20T14:00", "2026-10-20T16:00", true),
                reserva("2026-10-21T08:00", "2026-10-21T08:30", true),
                reserva("2026-10-26T09:59", "2026-10-26T11:00", true),
                reserva("2026-10-26T10:00", "2026-10-26T12:00", true));

        assertThat(OcupacaoDoRecurso.calcular(LAB, reservas, AGORA).horasReservadasNos7Dias())
                .isEqualTo(2 + 0.5 + 61 / 60.0);
    }

    @Test
    void semReservasNaoTemProxima() {
        OcupacaoDoRecurso ocupacao = OcupacaoDoRecurso.calcular(LAB, List.of(), AGORA);

        assertThat(ocupacao.reservasFuturas()).isZero();
        assertThat(ocupacao.proximaReserva()).isEmpty();
        assertThat(ocupacao.horasReservadasNos7Dias()).isZero();
    }
}
