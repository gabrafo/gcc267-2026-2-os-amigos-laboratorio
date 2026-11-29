package br.ufla.gcc267.laboratorio.reserva.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import br.ufla.gcc267.laboratorio.reserva.application.ConsultaCatalogo.Situacao;
import br.ufla.gcc267.laboratorio.reserva.domain.DadosInvalidosException;
import br.ufla.gcc267.laboratorio.reserva.domain.EstadoReserva;
import br.ufla.gcc267.laboratorio.reserva.domain.ManutencaoRecusada;
import br.ufla.gcc267.laboratorio.reserva.domain.MotivoDoCancelamento;
import br.ufla.gcc267.laboratorio.reserva.domain.Perfil;
import br.ufla.gcc267.laboratorio.reserva.domain.Periodo;
import br.ufla.gcc267.laboratorio.reserva.domain.Reserva;
import br.ufla.gcc267.laboratorio.reserva.domain.ReservaCancelada;
import br.ufla.gcc267.laboratorio.reserva.domain.ReservaConfirmada;
import br.ufla.gcc267.laboratorio.reserva.domain.Solicitante;
import br.ufla.gcc267.laboratorio.reserva.infrastructure.MensagensProcessadasEmMemoria;
import br.ufla.gcc267.laboratorio.reserva.infrastructure.PublicadorDeEventosEmMemoria;
import br.ufla.gcc267.laboratorio.reserva.infrastructure.ReservaRepositoryEmMemoria;

class ReservaServiceTest {

    // Segunda, 19/10/2026, 10:00 no campus = 13:00 UTC. O relogio esta em UTC de proposito.
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-10-19T13:00:00Z"), ZoneOffset.UTC);

    private final Map<UUID, Situacao> catalogo = new HashMap<>();
    private ReservaService servico;
    private ReservaRepositoryEmMemoria repositorio;
    private PublicadorDeEventosEmMemoria eventos;
    private UUID bancada;

    @BeforeEach
    void preparar() {
        catalogo.clear();
        bancada = recurso(Situacao.RESERVAVEL);
        repositorio = new ReservaRepositoryEmMemoria();
        eventos = new PublicadorDeEventosEmMemoria();
        servico = new ReservaService(repositorio, (id, perfil) -> catalogo.getOrDefault(id, Situacao.INEXISTENTE),
                eventos, new MensagensProcessadasEmMemoria(), RELOGIO);
    }

    private UUID recurso(Situacao situacao) {
        UUID id = UUID.randomUUID();
        catalogo.put(id, situacao);
        return id;
    }

    private Reserva solicitar(UUID recurso, String quem, Perfil perfil, String inicio, String fim) {
        return servico.solicitar(recurso, quem, perfil,
                LocalDateTime.parse("2026-10-20T" + inicio), LocalDateTime.parse("2026-10-20T" + fim));
    }

    @Test
    void confirmaReservaValida() {
        assertThat(solicitar(bancada, "prof@ufla.br", Perfil.DOCENTE, "14:00", "16:00")).isNotNull();
    }

    @Test
    void recusaPeriodoQueConflita() {
        solicitar(bancada, "prof@ufla.br", Perfil.DOCENTE, "14:00", "16:00");

        assertThatThrownBy(() -> solicitar(bancada, "outro@ufla.br", Perfil.DOCENTE, "15:00", "17:00"))
                .isInstanceOf(ConflitoDeAgendaException.class);
        assertThat(solicitar(bancada, "outro@ufla.br", Perfil.DOCENTE, "16:00", "18:00")).isNotNull();
    }

    @Test
    void reservaCanceladaLiberaOHorario() {
        Reserva primeira = solicitar(bancada, "prof@ufla.br", Perfil.DOCENTE, "14:00", "16:00");
        servico.cancelar(primeira.getId(), "prof@ufla.br");

        assertThat(solicitar(bancada, "outro@ufla.br", Perfil.DOCENTE, "14:00", "16:00")).isNotNull();
    }

    @Test
    void usaOFusoDoCampusEmServidorUtc() {
        // 10:00 no campus: 11:00 e aceito (1 hora exata), 10:30 nao.
        assertThat(solicitar(bancada, "a@ufla.br", Perfil.DOCENTE, "11:00", "12:00").getPeriodo()).isNotNull();
        assertThatThrownBy(() -> servico.solicitar(bancada, "a@ufla.br", Perfil.DOCENTE,
                LocalDateTime.parse("2026-10-19T10:30"), LocalDateTime.parse("2026-10-19T11:30")))
                .isInstanceOf(DadosInvalidosException.class);
    }

    @Test
    void recursoInexistenteOuIndisponivel() {
        assertThatThrownBy(() -> solicitar(UUID.randomUUID(), "a@ufla.br", Perfil.DOCENTE, "14:00", "16:00"))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        UUID emManutencao = recurso(Situacao.NAO_RESERVAVEL);
        assertThatThrownBy(() -> solicitar(emManutencao, "a@ufla.br", Perfil.DOCENTE, "14:00", "16:00"))
                .isInstanceOf(SolicitacaoRecusadaException.class);
    }

    @Test
    void discenteTemLimiteDeTresReservasAtivas() {
        solicitar(recurso(Situacao.RESERVAVEL), "joao@ufla.br", Perfil.DISCENTE, "08:00", "09:00");
        solicitar(recurso(Situacao.RESERVAVEL), "joao@ufla.br", Perfil.DISCENTE, "10:00", "11:00");
        solicitar(recurso(Situacao.RESERVAVEL), "joao@ufla.br", Perfil.DISCENTE, "12:00", "13:00");

        assertThatThrownBy(() -> solicitar(recurso(Situacao.RESERVAVEL), " JOAO@ufla.br", Perfil.DISCENTE,
                "14:00", "15:00"))
                .isInstanceOf(SolicitacaoRecusadaException.class);
    }

    @Test
    void confirmacaoPublicaReservaConfirmada() {
        Reserva reserva = solicitar(bancada, " Prof@ufla.br", Perfil.DOCENTE, "14:00", "16:00");

        assertThat(eventos.publicados()).singleElement()
                .isInstanceOfSatisfying(ReservaConfirmada.class, evento -> {
                    assertThat(evento.reservaId()).isEqualTo(reserva.getId());
                    assertThat(evento.recursoId()).isEqualTo(bancada);
                    assertThat(evento.solicitante()).isEqualTo("prof@ufla.br");
                    assertThat(evento.inicio()).isEqualTo(LocalDateTime.parse("2026-10-20T14:00"));
                    assertThat(evento.ocorridoEm()).isEqualTo(RELOGIO.instant());
                });
    }

    @Test
    void solicitacaoRecusadaNaoPublicaNada() {
        solicitar(bancada, "prof@ufla.br", Perfil.DOCENTE, "14:00", "16:00");

        assertThatThrownBy(() -> solicitar(bancada, "outro@ufla.br", Perfil.DOCENTE, "15:00", "17:00"))
                .isInstanceOf(ConflitoDeAgendaException.class);
        assertThat(eventos.publicados()).hasSize(1);
    }

    @Test
    void cancelamentoPublicaReservaCancelada() {
        Reserva reserva = solicitar(bancada, "prof@ufla.br", Perfil.DOCENTE, "14:00", "16:00");
        servico.cancelar(reserva.getId(), "prof@ufla.br");

        assertThat(eventos.publicados()).last()
                .isInstanceOfSatisfying(ReservaCancelada.class,
                        evento -> assertThat(evento.reservaId()).isEqualTo(reserva.getId()));
    }

    /** Grava direto no repositorio uma reserva de 19/10 (hoje, no relogio do teste) ou 20/10. */
    private Reserva jaGravada(UUID recurso, String inicio, String fim) {
        Reserva reserva = Reserva.reconstituir(UUID.randomUUID(), recurso, new Solicitante("prof@ufla.br"),
                Perfil.DOCENTE, new Periodo(LocalDateTime.parse(inicio), LocalDateTime.parse(fim)),
                EstadoReserva.CONFIRMADA);
        repositorio.salvar(reserva);
        return reserva;
    }

    private EstadoReserva estadoDe(Reserva reserva) {
        return repositorio.buscarPorId(reserva.getId()).orElseThrow().getEstado();
    }

    @Test
    void manutencaoCancelaSoAsReservasQueAindaNaoComecaram() {
        Reserva encerrada = jaGravada(bancada, "2026-10-19T07:00", "2026-10-19T08:00");
        Reserva amanha = jaGravada(bancada, "2026-10-20T14:00", "2026-10-20T16:00");
        Reserva depois = jaGravada(bancada, "2026-10-21T08:00", "2026-10-21T09:00");

        servico.tratarEnvioParaManutencao(UUID.randomUUID(), bancada);

        assertThat(estadoDe(amanha)).isEqualTo(EstadoReserva.CANCELADA);
        assertThat(estadoDe(depois)).isEqualTo(EstadoReserva.CANCELADA);
        assertThat(estadoDe(encerrada)).isEqualTo(EstadoReserva.CONFIRMADA);
        assertThat(eventos.publicados())
                .hasSize(2)
                .allSatisfy(evento -> assertThat(evento).isInstanceOfSatisfying(ReservaCancelada.class,
                        cancelada -> assertThat(cancelada.motivo()).isEqualTo(MotivoDoCancelamento.MANUTENCAO)));
    }

    @Test
    void recursoEmUsoRecusaAManutencaoSemCancelarNada() {
        Reserva emUso = jaGravada(bancada, "2026-10-19T09:00", "2026-10-19T11:00");
        Reserva amanha = jaGravada(bancada, "2026-10-20T14:00", "2026-10-20T16:00");

        servico.tratarEnvioParaManutencao(UUID.randomUUID(), bancada);

        assertThat(estadoDe(amanha)).isEqualTo(EstadoReserva.CONFIRMADA);
        assertThat(eventos.publicados()).singleElement()
                .isInstanceOfSatisfying(ManutencaoRecusada.class, recusada -> {
                    assertThat(recusada.recursoId()).isEqualTo(bancada);
                    assertThat(recusada.reservaEmUsoId()).isEqualTo(emUso.getId());
                });
    }

    @Test
    void mesmaMensagemDeManutencaoDuasVezesCancelaUmaVezSo() {
        jaGravada(bancada, "2026-10-20T14:00", "2026-10-20T16:00");
        UUID mensagem = UUID.randomUUID();

        servico.tratarEnvioParaManutencao(mensagem, bancada);
        servico.tratarEnvioParaManutencao(mensagem, bancada);

        assertThat(eventos.publicados()).hasSize(1);
    }

    @Test
    void cancelamentoPeloSolicitanteTemMotivoSolicitante() {
        Reserva reserva = solicitar(bancada, "prof@ufla.br", Perfil.DOCENTE, "14:00", "16:00");
        servico.cancelar(reserva.getId(), "prof@ufla.br");

        assertThat(eventos.publicados()).last().isInstanceOfSatisfying(ReservaCancelada.class,
                cancelada -> assertThat(cancelada.motivo()).isEqualTo(MotivoDoCancelamento.SOLICITANTE));
    }
}
