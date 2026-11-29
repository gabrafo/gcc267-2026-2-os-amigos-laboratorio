package br.ufla.gcc267.laboratorio.chassi.outbox;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;

/**
 * Envia ao RabbitMQ os eventos pendentes do Outbox, em ordem de gravacao (ADR 0005). So marca como
 * publicado depois da confirmacao do broker; se algo falhar, a transacao e desfeita e o lote e
 * tentado de novo no proximo ciclo. Entrega pelo menos uma vez: quem consome e idempotente.
 */
public class RelayDoOutbox {

    private static final Logger LOG = LoggerFactory.getLogger(RelayDoOutbox.class);

    private static final int LOTE = 100;
    private static final long ESPERA_CONFIRMACAO_MS = 5_000;

    private final JdbcClient jdbc;
    private final RabbitTemplate rabbit;
    private final String exchange;
    private final String sqlPendentes;
    private final String sqlMarcarPublicados;

    public RelayDoOutbox(JdbcClient jdbc, RabbitTemplate rabbit, OutboxProperties propriedades) {
        this.jdbc = jdbc;
        this.rabbit = rabbit;
        this.exchange = propriedades.exchange();
        // O nome da tabela ja foi validado em OutboxProperties. O SQL e montado uma vez, aqui.
        String tabela = propriedades.tabela();
        // SKIP LOCKED: com mais de uma instancia, cada uma pega um lote diferente.
        this.sqlPendentes = "SELECT id, tipo, routing_key, payload::text AS payload, correlation_id"
                + " FROM " + tabela
                + " WHERE publicado_em IS NULL ORDER BY sequencia LIMIT :lote FOR UPDATE SKIP LOCKED";
        this.sqlMarcarPublicados = "UPDATE " + tabela + " SET publicado_em = now() WHERE id IN (:ids)";
    }

    private record Pendente(UUID id, String tipo, String routingKey, String payload, String correlationId) {
    }

    @Scheduled(fixedDelayString = "${laboratorio.outbox.intervalo-ms:1000}")
    @Transactional
    public void publicarPendentes() {
        List<Pendente> pendentes = jdbc.sql(sqlPendentes)
                .param("lote", LOTE)
                .query((linha, numero) -> new Pendente(
                        linha.getObject("id", UUID.class),
                        linha.getString("tipo"),
                        linha.getString("routing_key"),
                        linha.getString("payload"),
                        linha.getString("correlation_id")))
                .list();
        if (pendentes.isEmpty()) {
            return;
        }

        rabbit.invoke(canal -> {
            for (Pendente evento : pendentes) {
                canal.send(exchange, evento.routingKey(), mensagem(evento));
            }
            canal.waitForConfirmsOrDie(ESPERA_CONFIRMACAO_MS);
            return null;
        });

        jdbc.sql(sqlMarcarPublicados)
                .param("ids", pendentes.stream().map(Pendente::id).toList())
                .update();
        LOG.info("{} evento(s) do Outbox publicado(s).", pendentes.size());
    }

    private static Message mensagem(Pendente evento) {
        return MessageBuilder.withBody(evento.payload().getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setContentEncoding(StandardCharsets.UTF_8.name())
                .setMessageId(evento.id().toString())
                .setType(evento.tipo())
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .setCorrelationId(evento.correlationId())
                .build();
    }
}
