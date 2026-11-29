package br.ufla.gcc267.laboratorio.catalogo.infrastructure.mensageria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import br.ufla.gcc267.laboratorio.catalogo.ContainersDeTeste;
import br.ufla.gcc267.laboratorio.catalogo.application.CatalogoService;
import br.ufla.gcc267.laboratorio.catalogo.domain.EstadoOperacional;
import br.ufla.gcc267.laboratorio.catalogo.domain.Recurso;
import br.ufla.gcc267.laboratorio.catalogo.domain.TipoRecurso;

/** Compensacao da SAGA de manutencao (SPEC 0004) com PostgreSQL e RabbitMQ de verdade. */
@SpringBootTest
@Import(ContainersDeTeste.class)
class ConsumidorDeEventosDaReservaTest {

    private static final Duration ESPERA = Duration.ofSeconds(15);

    @Autowired
    private CatalogoService catalogo;

    @Autowired
    private RabbitTemplate rabbit;

    @Autowired
    private JdbcClient jdbc;

    private void recusarManutencao(UUID recurso) {
        UUID mensagemId = UUID.randomUUID();
        String corpo = """
                {"eventoId": "%s", "recursoId": "%s", "reservaEmUsoId": "%s", "ocorridoEm": "2026-10-19T13:00:00Z"}
                """.formatted(mensagemId, recurso, UUID.randomUUID());
        Message mensagem = MessageBuilder.withBody(corpo.getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setMessageId(mensagemId.toString())
                .setType("ManutencaoRecusada")
                .build();
        rabbit.send(MensageriaCatalogoConfig.EXCHANGE_DA_RESERVA, "reserva.manutencao-recusada", mensagem);
    }

    @Test
    void manutencaoRecusadaDevolveORecursoADisponivelEPublicaAReversao() {
        Recurso lab = catalogo.cadastrar("Lab " + UUID.randomUUID(), TipoRecurso.LABORATORIO, "DCC", 30);
        catalogo.enviarParaManutencao(lab.getId());

        recusarManutencao(lab.getId());

        await().atMost(ESPERA).until(() -> catalogo.buscar(lab.getId()).getEstado() == EstadoOperacional.DISPONIVEL);
        assertThat(jdbc.sql("SELECT count(*) FROM catalogo.outbox"
                + " WHERE tipo = 'ManutencaoRevertida' AND payload ->> 'recursoId' = :id")
                .param("id", lab.getId().toString())
                .query(Long.class)
                .single()).isEqualTo(1);
    }
}
