-- Consumidor idempotente do Catalogo (ADR 0005): o message_id de cada mensagem ja processada.
CREATE TABLE catalogo.mensagem_processada (
    mensagem_id   uuid        PRIMARY KEY,
    processada_em timestamptz NOT NULL DEFAULT now()
);
