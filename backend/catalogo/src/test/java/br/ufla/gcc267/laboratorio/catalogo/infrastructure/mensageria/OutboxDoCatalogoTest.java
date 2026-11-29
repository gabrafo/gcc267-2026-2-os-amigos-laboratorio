package br.ufla.gcc267.laboratorio.catalogo.infrastructure.mensageria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import br.ufla.gcc267.laboratorio.catalogo.ContainersDeTeste;
import br.ufla.gcc267.laboratorio.catalogo.application.CatalogoService;
import br.ufla.gcc267.laboratorio.catalogo.domain.Recurso;
import br.ufla.gcc267.laboratorio.catalogo.domain.TipoRecurso;

/**
 * Do servico ate o broker: cada mudanca do recurso chega ao exchange catalogo.eventos, no formato da
 * SPEC 0004. Uma fila so deste teste escuta o exchange.
 */
@SpringBootTest
@Import(ContainersDeTeste.class)
class OutboxDoCatalogoTest {

    private static final String EXCHANGE = "catalogo.eventos";
    private static final String FILA = "teste.outbox-do-catalogo";
    private static final Duration ESPERA = Duration.ofSeconds(10);

    @Autowired
    private CatalogoService catalogo;

    @Autowired
    private RabbitTemplate rabbit;

    @Autowired
    private AmqpAdmin admin;

    @Autowired
    private JsonMapper json;

    @BeforeEach
    void escutarOExchange() {
        Queue fila = new Queue(FILA, true);
        admin.declareQueue(fila);
        admin.purgeQueue(FILA, false);
        admin.declareBinding(BindingBuilder.bind(fila).to(new TopicExchange(EXCHANGE)).with("catalogo.#"));
    }

    /** Recebe da fila do teste a proxima mensagem do recurso, ignorando as de outros testes. */
    private Message proximaMensagem(UUID recursoId) {
        return await().atMost(ESPERA).until(() -> {
            Message mensagem = rabbit.receive(FILA);
            return mensagem != null && corpo(mensagem).get("recursoId").asString().equals(recursoId.toString())
                    ? mensagem : null;
        }, m -> m != null);
    }

    private JsonNode corpo(Message mensagem) {
        return json.readTree(new String(mensagem.getBody(), StandardCharsets.UTF_8));
    }

    @Test
    void cadastroEManutencaoChegamAoBrokerNoFormatoDaSpec() {
        Recurso lab = catalogo.cadastrar("Lab " + UUID.randomUUID(), TipoRecurso.LABORATORIO, "DCC - sala 105", 30);
        catalogo.enviarParaManutencao(lab.getId());

        Message cadastro = proximaMensagem(lab.getId());
        assertThat(cadastro.getMessageProperties().getType()).isEqualTo("RecursoCadastrado");
        assertThat(cadastro.getMessageProperties().getReceivedRoutingKey()).isEqualTo("catalogo.recurso-cadastrado");

        Message manutencao = proximaMensagem(lab.getId());
        assertThat(manutencao.getMessageProperties().getType()).isEqualTo("RecursoEnviadoParaManutencao");
        assertThat(manutencao.getMessageProperties().getReceivedRoutingKey())
                .isEqualTo("catalogo.recurso-enviado-para-manutencao");
        JsonNode corpo = corpo(manutencao);
        assertThat(corpo.get("eventoId").asString()).isEqualTo(manutencao.getMessageProperties().getMessageId());
        assertThat(corpo.get("nome").asString()).isEqualTo(lab.getNome());
        assertThat(corpo.get("tipo").asString()).isEqualTo("LABORATORIO");
        assertThat(corpo.get("localizacao").asString()).isEqualTo("DCC - sala 105");
        assertThat(corpo.get("capacidade").asInt()).isEqualTo(30);
        assertThat(corpo.get("estado").asString()).isEqualTo("EM_MANUTENCAO");
        assertThat(corpo.get("ocorridoEm").asString()).endsWith("Z");
    }
}
