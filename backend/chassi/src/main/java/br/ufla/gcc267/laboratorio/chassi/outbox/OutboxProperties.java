package br.ufla.gcc267.laboratorio.chassi.outbox;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuracao do Outbox de um servico (ADR 0005). O intervalo do relay fica em
 * laboratorio.outbox.intervalo-ms (padrao: 1000).
 *
 * @param tabela tabela do Outbox, com o schema, ex.: reserva.outbox
 * @param exchange exchange do tipo topic em que o servico publica, ex.: reserva.eventos
 */
@ConfigurationProperties("laboratorio.outbox")
public record OutboxProperties(String tabela, String exchange) {

    public OutboxProperties {
        NomeDeTabela.validar(tabela);
        if (exchange == null || exchange.isBlank()) {
            throw new IllegalArgumentException("Defina laboratorio.outbox.exchange.");
        }
    }
}
