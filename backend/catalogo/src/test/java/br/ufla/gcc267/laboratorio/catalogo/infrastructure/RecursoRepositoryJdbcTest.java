package br.ufla.gcc267.laboratorio.catalogo.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import br.ufla.gcc267.laboratorio.catalogo.ContainersDeTeste;
import br.ufla.gcc267.laboratorio.catalogo.application.NomeDuplicadoException;
import br.ufla.gcc267.laboratorio.catalogo.domain.EstadoOperacional;
import br.ufla.gcc267.laboratorio.catalogo.domain.Recurso;
import br.ufla.gcc267.laboratorio.catalogo.domain.TipoRecurso;

// Cada teste roda em uma transacao desfeita ao final, entao o banco volta vazio para o proximo.
@SpringBootTest
@Import(ContainersDeTeste.class)
@Transactional
class RecursoRepositoryJdbcTest {

    @Autowired
    private RecursoRepositoryJdbc repositorio;

    @Test
    void gravaELeTodosOsCampos() {
        Recurso recurso = Recurso.cadastrar("Lab Redes", TipoRecurso.LABORATORIO, "DCC - sala 105", 30);
        repositorio.salvar(recurso);

        Recurso lido = repositorio.buscarPorId(recurso.getId()).orElseThrow();

        assertThat(lido).usingRecursiveComparison().isEqualTo(recurso);
        assertThat(repositorio.buscarPorId(UUID.randomUUID())).isEmpty();
    }

    @Test
    void salvarDeNovoAtualizaOEstado() {
        Recurso recurso = Recurso.cadastrar("Lab Redes", TipoRecurso.LABORATORIO, "DCC", 30);
        repositorio.salvar(recurso);

        Recurso paraAlterar = repositorio.buscarPorIdParaAlterar(recurso.getId()).orElseThrow();
        paraAlterar.enviarParaManutencao();
        repositorio.salvar(paraAlterar);

        assertThat(repositorio.buscarPorId(recurso.getId()).orElseThrow().getEstado())
                .isEqualTo(EstadoOperacional.EM_MANUTENCAO);
    }

    @Test
    void listaEmOrdemAlfabetica() {
        repositorio.salvar(Recurso.cadastrar("Lab Redes", TipoRecurso.LABORATORIO, "DCC", 30));
        repositorio.salvar(Recurso.cadastrar("bancada 1", TipoRecurso.BANCADA, "DCC", 2));
        repositorio.salvar(Recurso.cadastrar("Kit Arduino", TipoRecurso.EQUIPAMENTO, "DCC", 1));
        repositorio.salvar(Recurso.cadastrar("Zoologia", TipoRecurso.LABORATORIO, "DBI", 30));
        repositorio.salvar(Recurso.cadastrar("Óptica", TipoRecurso.LABORATORIO, "DFI", 30));

        // Outros testes do mesmo contexto gravam recursos que ficam no banco: olha so os deste teste.
        List<String> deste = List.of("Lab Redes", "bancada 1", "Kit Arduino", "Zoologia", "Óptica");
        assertThat(repositorio.listarTodos())
                .extracting(Recurso::getNome)
                .filteredOn(deste::contains)
                .containsExactly("bancada 1", "Kit Arduino", "Lab Redes", "Óptica", "Zoologia");
    }

    @Test
    void encontraNomeSemDiferenciarMaiusculas() {
        repositorio.salvar(Recurso.cadastrar("Lab Redes", TipoRecurso.LABORATORIO, "DCC", 30));

        assertThat(repositorio.existeComNome("lab redes")).isTrue();
        assertThat(repositorio.existeComNome(" LAB REDES ")).isTrue();
        assertThat(repositorio.existeComNome("Lab Software")).isFalse();
    }

    @Test
    void bancoRecusaNomeDuplicadoMesmoSemAVerificacaoDoServico() {
        repositorio.salvar(Recurso.cadastrar("Óptica", TipoRecurso.LABORATORIO, "DFI", 30));

        assertThatThrownBy(() -> repositorio.salvar(Recurso.cadastrar("óptica", TipoRecurso.LABORATORIO, "DFI", 30)))
                .isInstanceOf(NomeDuplicadoException.class);
    }
}
