package br.ufla.gcc267.laboratorio.reserva.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import br.ufla.gcc267.laboratorio.reserva.CatalogoSimuladoDeTeste;
import br.ufla.gcc267.laboratorio.reserva.ContainersDeTeste;
import br.ufla.gcc267.laboratorio.reserva.application.ConflitoDeAgendaException;
import br.ufla.gcc267.laboratorio.reserva.domain.EstadoReserva;
import br.ufla.gcc267.laboratorio.reserva.domain.Perfil;
import br.ufla.gcc267.laboratorio.reserva.domain.Periodo;
import br.ufla.gcc267.laboratorio.reserva.domain.Reserva;
import br.ufla.gcc267.laboratorio.reserva.domain.Solicitante;

// Cada teste roda em uma transacao desfeita ao final, entao o banco volta vazio para o proximo.
@SpringBootTest
@Import({ContainersDeTeste.class, CatalogoSimuladoDeTeste.class})
@Transactional
class ReservaRepositoryJdbcTest {

    private static final LocalDateTime AGORA = LocalDateTime.parse("2026-10-19T10:00");
    private static final Solicitante JOAO = new Solicitante("joao@ufla.br");

    @Autowired
    private ReservaRepositoryJdbc repositorio;

    private static Reserva reserva(UUID recurso, String inicio, String fim) {
        Periodo periodo = new Periodo(
                LocalDateTime.parse("2026-10-20T" + inicio), LocalDateTime.parse("2026-10-20T" + fim));
        return Reserva.solicitar(recurso, JOAO, Perfil.DOCENTE, periodo, AGORA);
    }

    @Test
    void gravaELeTodosOsCampos() {
        Reserva reserva = reserva(UUID.randomUUID(), "14:00", "16:00");
        repositorio.salvar(reserva);

        assertThat(repositorio.buscarPorId(reserva.getId()).orElseThrow())
                .usingRecursiveComparison().isEqualTo(reserva);
        assertThat(repositorio.buscarPorId(UUID.randomUUID())).isEmpty();
    }

    @Test
    void salvarDeNovoAtualizaOEstado() {
        Reserva reserva = reserva(UUID.randomUUID(), "14:00", "16:00");
        repositorio.salvar(reserva);

        Reserva paraAlterar = repositorio.buscarPorIdParaAlterar(reserva.getId()).orElseThrow();
        paraAlterar.cancelar(JOAO, AGORA);
        repositorio.salvar(paraAlterar);

        assertThat(repositorio.buscarPorId(reserva.getId()).orElseThrow().getEstado())
                .isEqualTo(EstadoReserva.CANCELADA);
    }

    @Test
    void listaPorRecursoEPorSolicitanteEmOrdemDeInicio() {
        UUID recurso = UUID.randomUUID();
        repositorio.salvar(reserva(recurso, "16:00", "18:00"));
        repositorio.salvar(reserva(recurso, "08:00", "10:00"));
        repositorio.salvar(reserva(UUID.randomUUID(), "12:00", "13:00"));

        assertThat(repositorio.listarPorRecurso(recurso))
                .extracting(r -> r.getPeriodo().inicio().toLocalTime().toString())
                .containsExactly("08:00", "16:00");
        assertThat(repositorio.listarPorSolicitante(new Solicitante(" JOAO@ufla.br")))
                .extracting(r -> r.getPeriodo().inicio().toLocalTime().toString())
                .containsExactly("08:00", "12:00", "16:00");
    }

    @Test
    void bancoRecusaReservasConfirmadasSobrepostas() {
        UUID recurso = UUID.randomUUID();
        repositorio.salvar(reserva(recurso, "14:00", "16:00"));

        assertThatThrownBy(() -> repositorio.salvar(reserva(recurso, "15:00", "17:00")))
                .isInstanceOf(ConflitoDeAgendaException.class);
    }

    @Test
    void bancoAceitaPeriodoEncostadoEReservaCanceladaNoMesmoHorario() {
        UUID recurso = UUID.randomUUID();
        Reserva cancelada = reserva(recurso, "14:00", "16:00");
        cancelada.cancelar(JOAO, AGORA);
        repositorio.salvar(cancelada);

        repositorio.salvar(reserva(recurso, "14:00", "16:00"));
        repositorio.salvar(reserva(recurso, "16:00", "18:00"));

        assertThat(repositorio.listarPorRecurso(recurso)).hasSize(3);
    }

    @Test
    void travarAgendaFuncionaDentroDaTransacao() {
        assertThatCode(() -> repositorio.travarAgenda(UUID.randomUUID(), JOAO)).doesNotThrowAnyException();
    }
}
