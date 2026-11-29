package br.ufla.gcc267.laboratorio.chassi.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class NomeDeTabelaTest {

    @Test
    void aceitaSchemaPontoTabela() {
        assertThat(NomeDeTabela.validar("reserva.outbox")).isEqualTo("reserva.outbox");
        assertThat(NomeDeTabela.validar("notificacao.mensagem_processada")).isNotNull();
    }

    @Test
    void recusaQualquerOutroFormato() {
        for (String invalido : new String[] {null, "", "outbox", "reserva.outbox; DROP TABLE x", "Reserva.Outbox"}) {
            assertThatThrownBy(() -> NomeDeTabela.validar(invalido)).isInstanceOf(IllegalArgumentException.class);
        }
    }
}
