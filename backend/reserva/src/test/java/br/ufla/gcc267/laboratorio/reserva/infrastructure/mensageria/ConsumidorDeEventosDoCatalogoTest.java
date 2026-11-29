package br.ufla.gcc267.laboratorio.reserva.infrastructure.mensageria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;

import br.ufla.gcc267.laboratorio.reserva.CatalogoSimuladoDeTeste;
import br.ufla.gcc267.laboratorio.reserva.ContainersDeTeste;
import br.ufla.gcc267.laboratorio.reserva.domain.EstadoReserva;
import br.ufla.gcc267.laboratorio.reserva.domain.Perfil;
import br.ufla.gcc267.laboratorio.reserva.domain.Periodo;
import br.ufla.gcc267.laboratorio.reserva.domain.Reserva;
import br.ufla.gcc267.laboratorio.reserva.domain.Solicitante;
import br.ufla.gcc267.laboratorio.reserva.infrastructure.ReservaRepositoryJdbc;

/**
 * Passo 2 da SAGA de manutencao (SPEC 0004) com PostgreSQL e RabbitMQ de verdade. O relogio e fixo em
 * segunda, 19/10/2026, 10:00 no campus, para que uma reserva "em uso" nao dependa da hora do teste.
 * Como a fila tem um so consumidor, as mensagens sao processadas na ordem de envio.
 */
@SpringBootTest
@Import({ContainersDeTeste.class, CatalogoSimuladoDeTeste.class,
        ConsumidorDeEventosDoCatalogoTest.RelogioFixo.class})
class ConsumidorDeEventosDoCatalogoTest {

    private static final Duration ESPERA = Duration.ofSeconds(15);

    @TestConfiguration(proxyBeanMethods = false)
    static class RelogioFixo {
        @Bean
        @Primary
        Clock relogioFixo() {
            return Clock.fixed(Instant.parse("2026-10-19T13:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired
    private ReservaRepositoryJdbc repositorio;

    @Autowired
    private RabbitTemplate rabbit;

    @Autowired
    private JdbcClient jdbc;

    private Reserva gravada(UUID recurso, String inicio, String fim) {
        Reserva reserva = Reserva.reconstituir(UUID.randomUUID(), recurso, new Solicitante("prof@ufla.br"),
                Perfil.DOCENTE, new Periodo(LocalDateTime.parse(inicio), LocalDateTime.parse(fim)),
                EstadoReserva.CONFIRMADA);
        repositorio.salvar(reserva);
        return reserva;
    }

    private void enviarParaManutencao(UUID mensagemId, UUID recurso) {
        String corpo = """
                {"eventoId": "%s", "recursoId": "%s", "nome": "Lab", "tipo": "LABORATORIO",
                 "localizacao": "DCC", "capacidade": 30, "estado": "EM_MANUTENCAO",
                 "ocorridoEm": "2026-10-19T13:00:00Z"}
                """.formatted(mensagemId, recurso);
        Message mensagem = MessageBuilder.withBody(corpo.getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setMessageId(mensagemId.toString())
                .setType("RecursoEnviadoParaManutencao")
                .build();
        rabbit.send(MensageriaReservaConfig.EXCHANGE_DO_CATALOGO, "catalogo.recurso-enviado-para-manutencao", mensagem);
    }

    private EstadoReserva estadoDe(Reserva reserva) {
        return repositorio.buscarPorId(reserva.getId()).orElseThrow().getEstado();
    }

    private long eventosNoOutbox(String tipo, String campo, UUID valor) {
        return jdbc.sql("SELECT count(*) FROM reserva.outbox WHERE tipo = :tipo"
                + " AND payload ->> '" + campo + "' = :valor")
                .param("tipo", tipo)
                .param("valor", valor.toString())
                .query(Long.class)
                .single();
    }

    @Test
    void manutencaoCancelaAsReservasFuturasUmaVezSoMesmoComMensagemRepetida() {
        UUID recurso = UUID.randomUUID();
        Reserva amanha = gravada(recurso, "2026-10-20T14:00", "2026-10-20T16:00");
        Reserva depois = gravada(recurso, "2026-10-21T08:00", "2026-10-21T09:00");
        UUID sentinela = UUID.randomUUID();
        Reserva daSentinela = gravada(sentinela, "2026-10-20T14:00", "2026-10-20T16:00");
        UUID mensagem = UUID.randomUUID();

        enviarParaManutencao(mensagem, recurso);
        enviarParaManutencao(mensagem, recurso);
        enviarParaManutencao(UUID.randomUUID(), sentinela);

        await().atMost(ESPERA).until(() -> estadoDe(daSentinela) == EstadoReserva.CANCELADA);
        assertThat(estadoDe(amanha)).isEqualTo(EstadoReserva.CANCELADA);
        assertThat(estadoDe(depois)).isEqualTo(EstadoReserva.CANCELADA);
        assertThat(eventosNoOutbox("ReservaCancelada", "recursoId", recurso)).isEqualTo(2);
        assertThat(jdbc.sql("SELECT payload ->> 'motivo' FROM reserva.outbox WHERE payload ->> 'reservaId' = :id")
                .param("id", amanha.getId().toString())
                .query(String.class)
                .single()).isEqualTo("MANUTENCAO");
    }

    @Test
    void recursoEmUsoPublicaManutencaoRecusada() {
        UUID recurso = UUID.randomUUID();
        Reserva emUso = gravada(recurso, "2026-10-19T09:00", "2026-10-19T11:00");
        Reserva amanha = gravada(recurso, "2026-10-20T14:00", "2026-10-20T16:00");

        enviarParaManutencao(UUID.randomUUID(), recurso);

        await().atMost(ESPERA).until(() -> eventosNoOutbox("ManutencaoRecusada", "recursoId", recurso) == 1);
        assertThat(eventosNoOutbox("ManutencaoRecusada", "reservaEmUsoId", emUso.getId())).isEqualTo(1);
        assertThat(estadoDe(amanha)).isEqualTo(EstadoReserva.CONFIRMADA);
        assertThat(eventosNoOutbox("ReservaCancelada", "recursoId", recurso)).isZero();
    }
}
