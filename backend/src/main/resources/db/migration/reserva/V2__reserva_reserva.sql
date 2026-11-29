-- Contexto de Reserva (ADR 0004): so este contexto le e escreve o schema reserva.
CREATE SCHEMA IF NOT EXISTS reserva;

-- Permite combinar igualdade de uuid e sobreposicao de intervalos na mesma exclusion constraint.
CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE reserva.reserva (
    id          uuid         PRIMARY KEY,
    recurso_id  uuid         NOT NULL,
    solicitante varchar(100) NOT NULL,
    perfil      varchar(20)  NOT NULL,
    inicio      timestamp    NOT NULL,
    fim         timestamp    NOT NULL,
    estado      varchar(20)  NOT NULL,

    -- Ultima barreira contra reservas sobrepostas (SPEC 0002). O intervalo e fechado no inicio e
    -- aberto no fim, entao periodos encostados nao conflitam. Canceladas nao ocupam a agenda.
    CONSTRAINT reserva_sem_sobreposicao EXCLUDE USING gist (
        recurso_id WITH =,
        tsrange(inicio, fim) WITH &&
    ) WHERE (estado = 'CONFIRMADA')
);

CREATE INDEX reserva_por_recurso ON reserva.reserva (recurso_id, inicio);
CREATE INDEX reserva_por_solicitante ON reserva.reserva (solicitante, inicio);
