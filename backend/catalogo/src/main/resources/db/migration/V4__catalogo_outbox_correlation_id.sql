-- Correlation-id da operacao que gerou o evento, enviado junto com a mensagem (ADR 0006).
ALTER TABLE catalogo.outbox ADD COLUMN correlation_id varchar(64);
