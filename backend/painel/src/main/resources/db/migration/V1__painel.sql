-- Read model do Painel (ADR 0009): copia, a partir dos eventos, so o que a consulta de ocupacao usa.
-- atualizado_em guarda o ocorridoEm do ultimo evento aplicado; evento mais antigo e ignorado.
CREATE SCHEMA IF NOT EXISTS painel;

CREATE TABLE painel.recurso (
    recurso_id    uuid         PRIMARY KEY,
    nome          varchar(100) NOT NULL,
    tipo          varchar(20)  NOT NULL,
    localizacao   varchar(100) NOT NULL,
    capacidade    integer      NOT NULL,
    estado        varchar(20)  NOT NULL,
    atualizado_em timestamptz  NOT NULL
);

-- Sem chave estrangeira para recurso: a reserva pode chegar antes do recurso (SPEC 0005).
CREATE TABLE painel.reserva (
    reserva_id    uuid        PRIMARY KEY,
    recurso_id    uuid        NOT NULL,
    inicio        timestamp   NOT NULL,
    fim           timestamp   NOT NULL,
    estado        varchar(20) NOT NULL,
    atualizado_em timestamptz NOT NULL
);

CREATE INDEX reserva_confirmada_por_fim ON painel.reserva (fim) WHERE estado = 'CONFIRMADA';

-- Consumidor idempotente (ADR 0005).
CREATE TABLE painel.mensagem_processada (
    mensagem_id   uuid        PRIMARY KEY,
    processada_em timestamptz NOT NULL DEFAULT now()
);
