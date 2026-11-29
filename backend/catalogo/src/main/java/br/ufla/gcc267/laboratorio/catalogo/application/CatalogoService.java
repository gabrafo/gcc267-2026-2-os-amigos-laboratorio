package br.ufla.gcc267.laboratorio.catalogo.application;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.ufla.gcc267.laboratorio.catalogo.domain.EstadoOperacional;
import br.ufla.gcc267.laboratorio.catalogo.domain.EventoDeRecurso;
import br.ufla.gcc267.laboratorio.catalogo.domain.Perfil;
import br.ufla.gcc267.laboratorio.catalogo.domain.Recurso;
import br.ufla.gcc267.laboratorio.catalogo.domain.RecursoRepository;
import br.ufla.gcc267.laboratorio.catalogo.domain.TipoDeEventoDeRecurso;
import br.ufla.gcc267.laboratorio.catalogo.domain.TipoRecurso;

/**
 * Casos de uso do Catalogo. Cada metodo roda em uma transacao. Dois cadastros simultaneos com o
 * mesmo nome esbarram no indice unico do banco, e a mudanca de estado bloqueia o recurso (ADR 0004).
 * Toda mudanca grava o evento correspondente na mesma transacao (SPEC 0004).
 */
@Service
@Transactional
public class CatalogoService {

    private static final Logger LOG = LoggerFactory.getLogger(CatalogoService.class);

    private final RecursoRepository repositorio;
    private final PublicadorDeEventos eventos;
    private final MensagensProcessadas processadas;
    private final Clock relogio;

    public CatalogoService(RecursoRepository repositorio, PublicadorDeEventos eventos,
            MensagensProcessadas processadas, Clock relogio) {
        this.repositorio = repositorio;
        this.eventos = eventos;
        this.processadas = processadas;
        this.relogio = relogio;
    }

    public Recurso cadastrar(String nome, TipoRecurso tipo, String localizacao, int capacidade) {
        Recurso recurso = Recurso.cadastrar(nome, tipo, localizacao, capacidade);
        if (repositorio.existeComNome(recurso.getNome())) {
            throw new NomeDuplicadoException(recurso.getNome());
        }
        repositorio.salvar(recurso);
        publicar(TipoDeEventoDeRecurso.RECURSO_CADASTRADO, recurso);
        LOG.info("Recurso {} cadastrado: \"{}\".", recurso.getId(), recurso.getNome());
        return recurso;
    }

    public List<Recurso> listar() {
        return repositorio.listarTodos();
    }

    public Recurso buscar(UUID id) {
        return repositorio.buscarPorId(id).orElseThrow(() -> new RecursoNaoEncontradoException(id));
    }

    /** Passo 1 da SAGA de manutencao (ADR 0008): a Reserva reage ao evento. */
    public Recurso enviarParaManutencao(UUID id) {
        return alterarEstado(id, Recurso::enviarParaManutencao, TipoDeEventoDeRecurso.RECURSO_ENVIADO_PARA_MANUTENCAO);
    }

    public Recurso liberar(UUID id) {
        return alterarEstado(id, Recurso::liberar, TipoDeEventoDeRecurso.RECURSO_LIBERADO);
    }

    public Recurso darBaixa(UUID id) {
        return alterarEstado(id, Recurso::darBaixa, TipoDeEventoDeRecurso.RECURSO_BAIXADO);
    }

    private Recurso alterarEstado(UUID id, Consumer<Recurso> transicao, TipoDeEventoDeRecurso evento) {
        Recurso recurso = repositorio.buscarPorIdParaAlterar(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException(id));
        transicao.accept(recurso);
        repositorio.salvar(recurso);
        publicar(evento, recurso);
        LOG.info("Recurso {} passou para {}.", id, recurso.getEstado());
        return recurso;
    }

    /**
     * Compensacao da SAGA de manutencao (SPEC 0004, ADR 0008), ao receber ManutencaoRecusada: o
     * recurso estava em uso, entao volta a Disponivel. Se o tecnico ja o liberou ou deu baixa nesse
     * meio-tempo, nada e feito. Uma segunda entrega da mesma mensagem nao tem efeito.
     */
    public void reverterManutencao(UUID mensagemId, UUID recursoId) {
        if (!processadas.registrarSeNova(mensagemId)) {
            return;
        }
        Optional<Recurso> encontrado = repositorio.buscarPorIdParaAlterar(recursoId);
        if (encontrado.isEmpty() || encontrado.get().getEstado() != EstadoOperacional.EM_MANUTENCAO) {
            LOG.info("Manutenção do recurso {} não revertida: o recurso não está mais em manutenção.", recursoId);
            return;
        }
        Recurso recurso = encontrado.get();
        recurso.liberar();
        repositorio.salvar(recurso);
        publicar(TipoDeEventoDeRecurso.MANUTENCAO_REVERTIDA, recurso);
        LOG.info("Manutenção do recurso {} revertida: havia uma reserva em uso.", recursoId);
    }

    private void publicar(TipoDeEventoDeRecurso tipo, Recurso recurso) {
        eventos.publicar(tipo, EventoDeRecurso.de(recurso, relogio.instant()));
    }

    public boolean podeSerReservadoPor(UUID id, Perfil perfil) {
        return buscar(id).podeSerReservadoPor(perfil);
    }
}
