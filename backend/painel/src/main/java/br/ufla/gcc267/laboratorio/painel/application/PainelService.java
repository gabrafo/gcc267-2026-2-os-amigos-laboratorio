package br.ufla.gcc267.laboratorio.painel.application;

import java.text.Collator;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.ufla.gcc267.laboratorio.painel.domain.OcupacaoDoRecurso;
import br.ufla.gcc267.laboratorio.painel.domain.PainelRepository;
import br.ufla.gcc267.laboratorio.painel.domain.RecursoNoPainel;
import br.ufla.gcc267.laboratorio.painel.domain.ReservaNoPainel;

/**
 * O lado de escrita aplica os eventos ao read model, um por transacao e de forma idempotente; o lado
 * de leitura monta a ocupacao so com o banco do Painel (SPEC 0005, ADR 0009).
 */
@Service
@Transactional
public class PainelService {

    /** Fuso do campus, como na SPEC 0002. */
    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private static final Collator ORDEM_ALFABETICA = Collator.getInstance(Locale.of("pt", "BR"));

    private final PainelRepository repositorio;
    private final MensagensProcessadas processadas;
    private final Clock relogio;

    public PainelService(PainelRepository repositorio, MensagensProcessadas processadas, Clock relogio) {
        this.repositorio = repositorio;
        this.processadas = processadas;
        this.relogio = relogio.withZone(FUSO);
    }

    public void aplicarRecurso(UUID mensagemId, RecursoNoPainel recurso) {
        if (processadas.registrarSeNova(mensagemId)) {
            repositorio.gravarRecurso(recurso);
        }
    }

    public void aplicarReserva(UUID mensagemId, ReservaNoPainel reserva) {
        if (processadas.registrarSeNova(mensagemId)) {
            repositorio.gravarReserva(reserva);
        }
    }

    @Transactional(readOnly = true)
    public List<OcupacaoDoRecurso> ocupacao() {
        LocalDateTime agora = LocalDateTime.now(relogio);
        List<ReservaNoPainel> reservas = repositorio.listarConfirmadasQueTerminamDepoisDe(agora);
        return repositorio.listarRecursos().stream()
                .sorted(Comparator.comparing(RecursoNoPainel::nome, ORDEM_ALFABETICA))
                .map(recurso -> OcupacaoDoRecurso.calcular(recurso, reservas, agora))
                .toList();
    }
}
