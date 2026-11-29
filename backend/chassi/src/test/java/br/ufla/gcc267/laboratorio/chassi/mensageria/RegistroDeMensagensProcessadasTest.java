package br.ufla.gcc267.laboratorio.chassi.mensageria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Registro de mensagens processadas contra um PostgreSQL real. */
@Testcontainers
class RegistroDeMensagensProcessadasTest {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    private static JdbcClient jdbc;

    @BeforeAll
    static void criarTabela() {
        jdbc = JdbcClient.create(
                new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword()));
        jdbc.sql("CREATE SCHEMA teste").update();
        jdbc.sql("CREATE TABLE teste.mensagem_processada (mensagem_id uuid PRIMARY KEY)").update();
    }

    @Test
    void registraAMensagemUmaVezSo() {
        RegistroDeMensagensProcessadas registro = new RegistroDeMensagensProcessadas(jdbc, "teste.mensagem_processada");
        UUID mensagem = UUID.randomUUID();

        assertThat(registro.registrarSeNova(mensagem)).isTrue();
        assertThat(registro.registrarSeNova(mensagem)).isFalse();
        assertThat(registro.registrarSeNova(UUID.randomUUID())).isTrue();
    }

    @Test
    void recusaNomeDeTabelaForaDoFormato() {
        assertThatThrownBy(() -> new RegistroDeMensagensProcessadas(jdbc, "teste.x; DROP TABLE y"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
