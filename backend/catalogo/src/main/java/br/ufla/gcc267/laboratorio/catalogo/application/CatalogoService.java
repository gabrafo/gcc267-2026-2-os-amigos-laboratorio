package br.ufla.gcc267.laboratorio.catalogo.application;

import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    private final RecursoRepository repositorio;
    private final PublicadorDeEventos eventos;
    private final Clock relogio;

    public CatalogoService(RecursoRepository repositorio, PublicadorDeEventos eventos, Clock relogio) {
        this.repositorio = repositorio;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    public Recurso cadastrar(String nome, TipoRecurso tipo, String localizacao, int capacidade) {
        Recurso recurso = Recurso.cadastrar(nome, tipo, localizacao, capacidade);
        if (repositorio.existeComNome(recurso.getNome())) {
            throw new NomeDuplicadoException(recurso.getNome());
        }
        repositorio.salvar(recurso);
        publicar(TipoDeEventoDeRecurso.RECURSO_CADASTRADO, recurso);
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
        return recurso;
    }

    private void publicar(TipoDeEventoDeRecurso tipo, Recurso recurso) {
        eventos.publicar(tipo, EventoDeRecurso.de(recurso, relogio.instant()));
    }

    public boolean podeSerReservadoPor(UUID id, Perfil perfil) {
        return buscar(id).podeSerReservadoPor(perfil);
    }
}
