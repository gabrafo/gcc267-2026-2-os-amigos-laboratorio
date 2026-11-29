package br.ufla.gcc267.laboratorio.catalogo.infrastructure.mensageria;

import org.springframework.stereotype.Component;

import br.ufla.gcc267.laboratorio.catalogo.application.PublicadorDeEventos;
import br.ufla.gcc267.laboratorio.catalogo.domain.EventoDeRecurso;
import br.ufla.gcc267.laboratorio.catalogo.domain.TipoDeEventoDeRecurso;
import br.ufla.gcc267.laboratorio.chassi.outbox.Outbox;

/**
 * Publica os eventos do Catalogo pelo Outbox do chassi, na tabela catalogo.outbox e no exchange
 * catalogo.eventos. Aqui fica o nome e a routing key de cada evento (SPEC 0004).
 */
@Component
public class OutboxDoCatalogo implements PublicadorDeEventos {

    private final Outbox outbox;

    public OutboxDoCatalogo(Outbox outbox) {
        this.outbox = outbox;
    }

    @Override
    public void publicar(TipoDeEventoDeRecurso tipo, EventoDeRecurso evento) {
        switch (tipo) {
            case RECURSO_CADASTRADO -> gravar("RecursoCadastrado", "catalogo.recurso-cadastrado", evento);
            case RECURSO_ENVIADO_PARA_MANUTENCAO -> gravar(
                    "RecursoEnviadoParaManutencao", "catalogo.recurso-enviado-para-manutencao", evento);
            case RECURSO_LIBERADO -> gravar("RecursoLiberado", "catalogo.recurso-liberado", evento);
            case RECURSO_BAIXADO -> gravar("RecursoBaixado", "catalogo.recurso-baixado", evento);
            case MANUTENCAO_REVERTIDA -> gravar("ManutencaoRevertida", "catalogo.manutencao-revertida", evento);
            default -> throw new IllegalArgumentException("Tipo de evento sem mapeamento: " + tipo);
        }
    }

    private void gravar(String nome, String routingKey, EventoDeRecurso evento) {
        outbox.gravar(evento.eventoId(), nome, routingKey, evento);
    }
}
