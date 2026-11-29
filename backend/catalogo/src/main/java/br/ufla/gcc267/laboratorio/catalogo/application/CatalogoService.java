package br.ufla.gcc267.laboratorio.catalogo.application;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.ufla.gcc267.laboratorio.catalogo.domain.Perfil;
import br.ufla.gcc267.laboratorio.catalogo.domain.Recurso;
import br.ufla.gcc267.laboratorio.catalogo.domain.RecursoRepository;
import br.ufla.gcc267.laboratorio.catalogo.domain.TipoRecurso;

/**
 * Casos de uso do Catalogo. Cada metodo roda em uma transacao. Dois cadastros simultaneos com o
 * mesmo nome esbarram no indice unico do banco, e a mudanca de estado bloqueia o recurso (ADR 0004).
 */
@Service
@Transactional
public class CatalogoService {

    private final RecursoRepository repositorio;

    public CatalogoService(RecursoRepository repositorio) {
        this.repositorio = repositorio;
    }

    public Recurso cadastrar(String nome, TipoRecurso tipo, String localizacao, int capacidade) {
        Recurso recurso = Recurso.cadastrar(nome, tipo, localizacao, capacidade);
        if (repositorio.existeComNome(recurso.getNome())) {
            throw new NomeDuplicadoException(recurso.getNome());
        }
        repositorio.salvar(recurso);
        return recurso;
    }

    public List<Recurso> listar() {
        return repositorio.listarTodos();
    }

    public Recurso buscar(UUID id) {
        return repositorio.buscarPorId(id).orElseThrow(() -> new RecursoNaoEncontradoException(id));
    }

    public Recurso enviarParaManutencao(UUID id) {
        return alterarEstado(id, Recurso::enviarParaManutencao);
    }

    public Recurso liberar(UUID id) {
        return alterarEstado(id, Recurso::liberar);
    }

    public Recurso darBaixa(UUID id) {
        return alterarEstado(id, Recurso::darBaixa);
    }

    private Recurso alterarEstado(UUID id, Consumer<Recurso> transicao) {
        Recurso recurso = repositorio.buscarPorIdParaAlterar(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException(id));
        transicao.accept(recurso);
        repositorio.salvar(recurso);
        return recurso;
    }

    public boolean podeSerReservadoPor(UUID id, Perfil perfil) {
        return buscar(id).podeSerReservadoPor(perfil);
    }
}
