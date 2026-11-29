package br.ufla.gcc267.laboratorio.chassi.outbox;

import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.json.JsonMapper;

import br.ufla.gcc267.laboratorio.chassi.correlacao.Correlacao;

/**
 * Grava um evento na tabela de Outbox do servico (ADR 0005). Nao fala com o broker: quem envia e o
 * RelayDoOutbox. MANDATORY garante que a gravacao acontece na transacao de quem alterou o agregado.
 * O correlation-id da operacao vai junto, para seguir na mensagem (ADR 0006).
 */
public class Outbox {

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final String sqlGravar;

    public Outbox(JdbcClient jdbc, JsonMapper json, OutboxProperties propriedades) {
        this.jdbc = jdbc;
        this.json = json;
        // O nome da tabela ja foi validado em OutboxProperties. O SQL e montado uma vez, aqui.
        this.sqlGravar = "INSERT INTO " + propriedades.tabela() + " (id, tipo, routing_key, payload, correlation_id)"
                + " VALUES (:id, :tipo, :routingKey, CAST(:payload AS jsonb), :correlationId)";
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void gravar(UUID eventoId, String tipo, String routingKey, Object evento) {
        jdbc.sql(sqlGravar)
                .param("id", eventoId)
                .param("tipo", tipo)
                .param("routingKey", routingKey)
                .param("payload", json.writeValueAsString(evento))
                .param("correlationId", Correlacao.atual())
                .update();
    }
}
