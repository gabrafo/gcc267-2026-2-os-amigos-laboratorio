package br.ufla.gcc267.laboratorio.reserva.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.ufla.gcc267.laboratorio.reserva.domain.ManutencaoRecusada;
import br.ufla.gcc267.laboratorio.reserva.domain.MotivoDoCancelamento;
import br.ufla.gcc267.laboratorio.reserva.domain.Perfil;
import br.ufla.gcc267.laboratorio.reserva.domain.Periodo;
import br.ufla.gcc267.laboratorio.reserva.domain.Reserva;
import br.ufla.gcc267.laboratorio.reserva.domain.ReservaCancelada;
import br.ufla.gcc267.laboratorio.reserva.domain.ReservaConfirmada;
import br.ufla.gcc267.laboratorio.reserva.domain.ReservaRepository;
import br.ufla.gcc267.laboratorio.reserva.domain.Solicitante;

/** Casos de uso da Reserva (SPEC 0002). Cada metodo roda em uma transacao. */
@Service
@Transactional
public class ReservaService {

    private static final Logger LOG = LoggerFactory.getLogger(ReservaService.class);

    /** Fuso do campus. O "agora" e calculado nele, qualquer que seja o fuso do servidor. */
    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private final ReservaRepository repositorio;
    private final ConsultaCatalogo catalogo;
    private final PublicadorDeEventos eventos;
    private final MensagensProcessadas processadas;
    private final Clock relogio;

    public ReservaService(ReservaRepository repositorio, ConsultaCatalogo catalogo, PublicadorDeEventos eventos,
            MensagensProcessadas processadas, Clock relogio) {
        this.repositorio = repositorio;
        this.catalogo = catalogo;
        this.eventos = eventos;
        this.processadas = processadas;
        this.relogio = relogio.withZone(FUSO);
    }

    public Reserva solicitar(UUID recursoId, String solicitante, Perfil perfil, LocalDateTime inicio,
            LocalDateTime fim) {
        Reserva reserva = Reserva.solicitar(
                recursoId, new Solicitante(solicitante), perfil, new Periodo(inicio, fim), agora());

        // Passo 3: le outro contexto, por isso fica fora do bloco atomico.
        switch (catalogo.consultar(recursoId, perfil)) {
            case INEXISTENTE -> throw new RecursoNaoEncontradoException(recursoId);
            case NAO_RESERVAVEL -> throw new SolicitacaoRecusadaException(
                    "O recurso não está disponível ou não pode ser reservado pelo perfil " + perfil + ".");
            case RESERVAVEL -> { }
            default -> throw new IllegalStateException();
        }

        confirmar(reserva);
        return reserva;
    }

    /**
     * Passos 4 a 6, e a gravacao do evento de confirmacao na mesma transacao (SPEC 0003). A trava
     * vale ate o fim da transacao, para que duas solicitacoes simultaneas nao passem juntas pelo
     * limite ou pelo conflito, mesmo com varias instancias da aplicacao (ADR 0004).
     */
    private void confirmar(Reserva reserva) {
        repositorio.travarAgenda(reserva.getRecursoId(), reserva.getSolicitante());
        LocalDateTime agora = agora();
        long ativas = repositorio.listarPorSolicitante(reserva.getSolicitante()).stream()
                .filter(r -> r.estaAtiva(agora))
                .count();
        if (ativas >= reserva.getPerfil().getLimiteDeReservasAtivas()) {
            throw new SolicitacaoRecusadaException("Limite de "
                    + reserva.getPerfil().getLimiteDeReservasAtivas() + " reservas ativas atingido.");
        }
        boolean conflita = repositorio.listarPorRecurso(reserva.getRecursoId()).stream()
                .anyMatch(r -> r.ocupa(reserva.getPeriodo()));
        if (conflita) {
            throw new ConflitoDeAgendaException();
        }
        repositorio.salvar(reserva);
        eventos.publicar(ReservaConfirmada.de(reserva, relogio.instant()));
        LOG.info("Reserva {} confirmada para o recurso {}.", reserva.getId(), reserva.getRecursoId());
    }

    public Reserva cancelar(UUID id, String solicitante) {
        Reserva reserva = repositorio.buscarPorIdParaAlterar(id)
                .orElseThrow(() -> new ReservaNaoEncontradaException(id));
        reserva.cancelar(new Solicitante(solicitante), agora());
        repositorio.salvar(reserva);
        eventos.publicar(ReservaCancelada.de(reserva, MotivoDoCancelamento.SOLICITANTE, relogio.instant()));
        LOG.info("Reserva {} cancelada pelo solicitante.", id);
        return reserva;
    }

    /**
     * Passo 2 da SAGA de manutencao (SPEC 0004, ADR 0008), ao receber RecursoEnviadoParaManutencao.
     * Com uma reserva em uso, nada e cancelado e o Catalogo e avisado para desfazer a manutencao; sem
     * ela, as reservas que ainda nao comecaram sao canceladas. Tudo em uma transacao, junto com o
     * registro da mensagem: uma segunda entrega da mesma mensagem nao tem efeito.
     */
    public void tratarEnvioParaManutencao(UUID mensagemId, UUID recursoId) {
        if (!processadas.registrarSeNova(mensagemId)) {
            return;
        }
        repositorio.travarRecurso(recursoId);
        LocalDateTime agora = agora();
        List<Reserva> doRecurso = repositorio.listarPorRecurso(recursoId);

        Optional<Reserva> emUso = doRecurso.stream().filter(r -> r.estaEmUso(agora)).findFirst();
        if (emUso.isPresent()) {
            eventos.publicar(ManutencaoRecusada.de(recursoId, emUso.get(), relogio.instant()));
            LOG.info("Manutenção do recurso {} recusada: a reserva {} está em uso.", recursoId, emUso.get().getId());
            return;
        }
        int canceladas = 0;
        for (Reserva reserva : doRecurso) {
            if (reserva.aindaNaoComecou(agora)) {
                reserva.cancelarPorManutencao(agora);
                repositorio.salvar(reserva);
                eventos.publicar(ReservaCancelada.de(reserva, MotivoDoCancelamento.MANUTENCAO, relogio.instant()));
                canceladas++;
            }
        }
        LOG.info("Manutenção do recurso {}: {} reserva(s) cancelada(s).", recursoId, canceladas);
    }

    public List<Reserva> agendaDoRecurso(UUID recursoId) {
        return repositorio.listarPorRecurso(recursoId);
    }

    public List<Reserva> reservasDoSolicitante(String solicitante) {
        return repositorio.listarPorSolicitante(new Solicitante(solicitante));
    }

    private LocalDateTime agora() {
        return LocalDateTime.now(relogio);
    }
}
