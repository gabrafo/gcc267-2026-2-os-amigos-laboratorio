-- Outbox transacional da Reserva (ADR 0005). O evento e gravado na mesma transacao da reserva e
-- enviado ao RabbitMQ depois, pelo relay. publicado_em nulo indica evento ainda nao enviado.
CREATE TABLE reserva.outbox (
    id           uuid         PRIMARY KEY,
    sequencia    bigint       GENERATED ALWAYS AS IDENTITY,
    tipo         varchar(50)  NOT NULL,
    routing_key  varchar(100) NOT NULL,
    payload      jsonb        NOT NULL,
    criado_em    timestamptz  NOT NULL DEFAULT now(),
    publicado_em timestamptz
);

CREATE INDEX outbox_pendentes ON reserva.outbox (sequencia) WHERE publicado_em IS NULL;
