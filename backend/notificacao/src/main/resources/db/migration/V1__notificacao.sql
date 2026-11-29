-- Contexto de Notificacao (ADR 0004): so este contexto le e escreve o schema notificacao.
CREATE SCHEMA IF NOT EXISTS notificacao;

-- Historico de envios (SPEC 0003).
CREATE TABLE notificacao.notificacao (
    id           uuid         PRIMARY KEY,
    destinatario varchar(100) NOT NULL,
    tipo         varchar(30)  NOT NULL,
    mensagem     varchar(500) NOT NULL,
    reserva_id   uuid         NOT NULL,
    enviada_em   timestamptz  NOT NULL
);

CREATE INDEX notificacao_por_destinatario ON notificacao.notificacao (destinatario, enviada_em DESC);

-- Consumidor idempotente (ADR 0005): o message_id de cada mensagem ja processada.
CREATE TABLE notificacao.mensagem_processada (
    mensagem_id   uuid        PRIMARY KEY,
    processada_em timestamptz NOT NULL DEFAULT now()
);
