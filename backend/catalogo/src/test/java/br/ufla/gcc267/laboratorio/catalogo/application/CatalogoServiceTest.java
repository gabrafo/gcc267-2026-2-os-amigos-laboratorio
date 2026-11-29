package br.ufla.gcc267.laboratorio.catalogo.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import br.ufla.gcc267.laboratorio.catalogo.domain.EstadoOperacional;
import br.ufla.gcc267.laboratorio.catalogo.domain.EventoDeRecurso;
import br.ufla.gcc267.laboratorio.catalogo.domain.Recurso;
import br.ufla.gcc267.laboratorio.catalogo.domain.TipoDeEventoDeRecurso;
import br.ufla.gcc267.laboratorio.catalogo.domain.TipoRecurso;
import br.ufla.gcc267.laboratorio.catalogo.domain.TransicaoInvalidaException;
import br.ufla.gcc267.laboratorio.catalogo.infrastructure.PublicadorDeEventosEmMemoria;
import br.ufla.gcc267.laboratorio.catalogo.infrastructure.RecursoRepositoryEmMemoria;

class CatalogoServiceTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-10-19T13:00:00Z"), ZoneOffset.UTC);

    private PublicadorDeEventosEmMemoria eventos;
    private CatalogoService catalogo;

    @BeforeEach
    void preparar() {
        eventos = new PublicadorDeEventosEmMemoria();
        catalogo = new CatalogoService(new RecursoRepositoryEmMemoria(), eventos, RELOGIO);
    }

    @Test
    void cadaMudancaPublicaOEventoComOsDadosDoRecurso() {
        Recurso lab = catalogo.cadastrar("Lab Redes", TipoRecurso.LABORATORIO, "DCC", 30);
        catalogo.enviarParaManutencao(lab.getId());
        catalogo.liberar(lab.getId());
        catalogo.darBaixa(lab.getId());

        assertThat(eventos.tipos()).containsExactly(
                TipoDeEventoDeRecurso.RECURSO_CADASTRADO,
                TipoDeEventoDeRecurso.RECURSO_ENVIADO_PARA_MANUTENCAO,
                TipoDeEventoDeRecurso.RECURSO_LIBERADO,
                TipoDeEventoDeRecurso.RECURSO_BAIXADO);
        EventoDeRecurso ultimo = eventos.ultimo();
        assertThat(ultimo.recursoId()).isEqualTo(lab.getId());
        assertThat(ultimo.nome()).isEqualTo("Lab Redes");
        assertThat(ultimo.estado()).isEqualTo(EstadoOperacional.BAIXADO);
        assertThat(ultimo.ocorridoEm()).isEqualTo(RELOGIO.instant());
    }

    @Test
    void transicaoInvalidaNaoPublicaNada() {
        Recurso lab = catalogo.cadastrar("Lab Redes", TipoRecurso.LABORATORIO, "DCC", 30);

        assertThatThrownBy(() -> catalogo.liberar(lab.getId())).isInstanceOf(TransicaoInvalidaException.class);
        assertThat(eventos.tipos()).containsExactly(TipoDeEventoDeRecurso.RECURSO_CADASTRADO);
    }
}
