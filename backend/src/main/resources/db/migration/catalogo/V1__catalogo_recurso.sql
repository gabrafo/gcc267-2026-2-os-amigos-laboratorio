-- Contexto de Catalogo (ADR 0004): so este contexto le e escreve o schema catalogo.
CREATE SCHEMA IF NOT EXISTS catalogo;

CREATE TABLE catalogo.recurso (
    id          uuid         PRIMARY KEY,
    nome        varchar(100) NOT NULL,
    tipo        varchar(20)  NOT NULL,
    localizacao varchar(100) NOT NULL,
    capacidade  integer      NOT NULL,
    estado      varchar(20)  NOT NULL
);

-- Nome unico sem diferenciar maiusculas (SPEC 0001). Garante a regra mesmo com cadastros simultaneos.
CREATE UNIQUE INDEX recurso_nome_unico ON catalogo.recurso (lower(nome));
