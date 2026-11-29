package br.ufla.gcc267.laboratorio.reserva.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import br.ufla.gcc267.laboratorio.ContainersDeTeste;
import br.ufla.gcc267.laboratorio.catalogo.application.CatalogoService;
import br.ufla.gcc267.laboratorio.catalogo.domain.TipoRecurso;
import br.ufla.gcc267.laboratorio.reserva.domain.EstadoReserva;
import br.ufla.gcc267.laboratorio.reserva.domain.Perfil;

/**
 * Solicitacoes simultaneas contra o PostgreSQL de verdade, cada uma na propria transacao. Prova que a
 * trava da agenda (ADR 0004) mantem as regras de conflito e de limite com concorrencia real.
 */
@SpringBootTest
@Import(ContainersDeTeste.class)
class ReservaConcorrenciaTest {

    private static final int SOLICITACOES = 8;

    @Autowired
    private ReservaService reservas;

    @Autowired
    private CatalogoService catalogo;

    /** Amanha, no fuso do campus: sempre dentro da antecedencia minima e maxima. */
    private static LocalDateTime amanhaAs(int hora) {
        return LocalDate.now(ReservaService.FUSO).plusDays(1).atTime(hora, 0);
    }

    private UUID bancadaNova() {
        return catalogo.cadastrar("Bancada " + UUID.randomUUID(), TipoRecurso.BANCADA, "DCC", 2).getId();
    }

    private static long confirmadas(List<Callable<Boolean>> tarefas) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(tarefas.size());
        try {
            long total = 0;
            for (Future<Boolean> resultado : executor.invokeAll(tarefas)) {
                total += resultado.get() ? 1 : 0;
            }
            return total;
        } finally {
            executor.shutdown();
        }
    }

    @Test
    void solicitacoesSimultaneasParaOMesmoHorarioConfirmamSoUma() throws Exception {
        UUID bancada = bancadaNova();
        List<Callable<Boolean>> tarefas = new ArrayList<>();
        for (int i = 0; i < SOLICITACOES; i++) {
            String quem = "pessoa" + i + "@ufla.br";
            tarefas.add(() -> {
                try {
                    reservas.solicitar(bancada, quem, Perfil.DOCENTE, amanhaAs(14), amanhaAs(16));
                    return true;
                } catch (ConflitoDeAgendaException e) {
                    return false;
                }
            });
        }

        assertThat(confirmadas(tarefas)).isEqualTo(1);
        assertThat(reservas.agendaDoRecurso(bancada))
                .filteredOn(r -> r.getEstado() == EstadoReserva.CONFIRMADA)
                .hasSize(1);
    }

    @Test
    void discenteNaoPassaDoLimiteComSolicitacoesSimultaneas() throws Exception {
        String discente = "discente-" + UUID.randomUUID() + "@ufla.br";
        List<Callable<Boolean>> tarefas = new ArrayList<>();
        for (int i = 0; i < SOLICITACOES; i++) {
            UUID bancada = bancadaNova();
            tarefas.add(() -> {
                try {
                    reservas.solicitar(bancada, discente, Perfil.DISCENTE, amanhaAs(14), amanhaAs(16));
                    return true;
                } catch (SolicitacaoRecusadaException e) {
                    return false;
                }
            });
        }

        assertThat(confirmadas(tarefas)).isEqualTo(Perfil.DISCENTE.getLimiteDeReservasAtivas());
    }
}
