package br.ufla.gcc267.laboratorio.chassi.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import tools.jackson.databind.json.JsonMapper;

import br.ufla.gcc267.laboratorio.chassi.correlacao.Correlacao;

/**
 * Outbox e relay contra PostgreSQL e RabbitMQ reais. Os objetos sao montados a mao, sem contexto do
 * Spring, entao as anotacoes de transacao nao se aplicam aqui: cada comando roda em autocommit.
 */
@Testcontainers
class OutboxERelayTest {

    private static final String TABELA = "teste.outbox";
    private static final String EXCHANGE = "teste.eventos";
    private static final String FILA = "teste.todos-os-eventos";

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    @Container
    static final RabbitMQContainer RABBITMQ = new RabbitMQContainer("rabbitmq:4-management-alpine");

    private static CachingConnectionFactory conexao;
    private static RabbitTemplate rabbit;
    private static JdbcClient jdbc;

    private Outbox outbox;
    private RelayDoOutbox relay;

    private record EventoDeTeste(String nome) {
    }

    @BeforeAll
    static void criarTabelaEFila() {
        jdbc = JdbcClient.create(
                new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword()));
        jdbc.sql("CREATE SCHEMA teste").update();
        jdbc.sql("""
                CREATE TABLE teste.outbox (
                    id             uuid         PRIMARY KEY,
                    sequencia      bigint       GENERATED ALWAYS AS IDENTITY,
                    tipo           varchar(50)  NOT NULL,
                    routing_key    varchar(100) NOT NULL,
                    payload        jsonb        NOT NULL,
                    criado_em      timestamptz  NOT NULL DEFAULT now(),
                    publicado_em   timestamptz,
                    correlation_id varchar(64)
                )""").update();

        conexao = new CachingConnectionFactory(RABBITMQ.getHost(), RABBITMQ.getAmqpPort());
        conexao.setUsername(RABBITMQ.getAdminUsername());
        conexao.setPassword(RABBITMQ.getAdminPassword());
        // O relay espera a confirmacao do broker (waitForConfirmsOrDie).
        conexao.setPublisherConfirmType(CachingConnectionFactory.ConfirmType.SIMPLE);
        rabbit = new RabbitTemplate(conexao);

        RabbitAdmin admin = new RabbitAdmin(conexao);
        TopicExchange exchange = new TopicExchange(EXCHANGE);
        Queue fila = new Queue(FILA);
        admin.declareExchange(exchange);
        admin.declareQueue(fila);
        admin.declareBinding(BindingBuilder.bind(fila).to(exchange).with("#"));
    }

    @AfterAll
    static void fecharConexao() {
        conexao.destroy();
    }

    @BeforeEach
    void montar() {
        jdbc.sql("DELETE FROM teste.outbox").update();
        OutboxProperties propriedades = new OutboxProperties(TABELA, EXCHANGE);
        outbox = new Outbox(jdbc, JsonMapper.builder().build(), propriedades);
        relay = new RelayDoOutbox(jdbc, rabbit, propriedades);
    }

    @Test
    void gravaOEventoComOCorrelationIdDaOperacao() {
        UUID id = UUID.randomUUID();
        Correlacao.executarCom("abc-123", () -> outbox.gravar(id, "RecursoCadastrado", "recurso.cadastrado",
                new EventoDeTeste("Laboratório de Redes")));

        var linha = jdbc.sql("SELECT tipo, routing_key, payload->>'nome' AS nome, correlation_id, publicado_em"
                + " FROM teste.outbox WHERE id = :id")
                .param("id", id)
                .query()
                .singleRow();
        assertThat(linha).containsEntry("tipo", "RecursoCadastrado")
                .containsEntry("routing_key", "recurso.cadastrado")
                .containsEntry("nome", "Laboratório de Redes")
                .containsEntry("correlation_id", "abc-123")
                .containsEntry("publicado_em", null);
    }

    @Test
    void relayPublicaOsPendentesEmOrdemEMarcaComoPublicados() {
        UUID primeiro = UUID.randomUUID();
        UUID segundo = UUID.randomUUID();
        Correlacao.executarCom("abc-123", () -> {
            outbox.gravar(primeiro, "RecursoCadastrado", "recurso.cadastrado", new EventoDeTeste("A"));
            outbox.gravar(segundo, "RecursoEnviadoParaManutencao", "recurso.manutencao", new EventoDeTeste("B"));
        });

        relay.publicarPendentes();

        Message mensagem = rabbit.receive(FILA, 5_000);
        assertThat(mensagem).isNotNull();
        // O PostgreSQL normaliza o jsonb, entao a comparacao e do conteudo, e nao do texto.
        JsonMapper json = JsonMapper.builder().build();
        assertThat(json.readTree(new String(mensagem.getBody(), StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree("{\"nome\":\"A\"}"));
        assertThat(mensagem.getMessageProperties().getMessageId()).isEqualTo(primeiro.toString());
        assertThat(mensagem.getMessageProperties().getType()).isEqualTo("RecursoCadastrado");
        assertThat(mensagem.getMessageProperties().getReceivedRoutingKey()).isEqualTo("recurso.cadastrado");
        assertThat(mensagem.getMessageProperties().getCorrelationId()).isEqualTo("abc-123");
        assertThat(mensagem.getMessageProperties().getReceivedDeliveryMode()).isEqualTo(MessageDeliveryMode.PERSISTENT);

        Message seguinte = rabbit.receive(FILA, 5_000);
        assertThat(seguinte).isNotNull();
        assertThat(seguinte.getMessageProperties().getMessageId()).isEqualTo(segundo.toString());

        assertThat(jdbc.sql("SELECT count(*) FROM teste.outbox WHERE publicado_em IS NULL").query(Long.class).single())
                .isZero();
    }

    @Test
    void relaySemPendentesNaoPublicaNada() {
        relay.publicarPendentes();

        assertThat(rabbit.receive(FILA, 500)).isNull();
    }

    @Test
    void eventoJaPublicadoNaoEEnviadoDeNovo() {
        outbox.gravar(UUID.randomUUID(), "RecursoCadastrado", "recurso.cadastrado", new EventoDeTeste("A"));
        relay.publicarPendentes();
        assertThat(rabbit.receive(FILA, 5_000)).isNotNull();

        relay.publicarPendentes();

        assertThat(rabbit.receive(FILA, 500)).isNull();
    }
}
