-- Outbox transacional do Catalogo (ADR 0005), no mesmo formato do da Reserva. O evento e gravado na
-- mesma transacao da mudanca do recurso e enviado ao RabbitMQ depois, pelo relay do chassi.
CREATE TABLE catalogo.outbox (
    id           uuid         PRIMARY KEY,
    sequencia    bigint       GENERATED ALWAYS AS IDENTITY,
    tipo         varchar(50)  NOT NULL,
    routing_key  varchar(100) NOT NULL,
    payload      jsonb        NOT NULL,
    criado_em    timestamptz  NOT NULL DEFAULT now(),
    publicado_em timestamptz
);

CREATE INDEX outbox_pendentes ON catalogo.outbox (sequencia) WHERE publicado_em IS NULL;
