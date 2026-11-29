# gcc267-2026-2-os-amigos-laboratorio

[![CI](https://github.com/gabrafo/gcc267-2026-2-os-amigos-laboratorio/actions/workflows/ci.yml/badge.svg)](https://github.com/gabrafo/gcc267-2026-2-os-amigos-laboratorio/actions/workflows/ci.yml)

Repositório para a disciplina Projeto Integrador I (GCC267) do curso de Sistemas de Informação da
Universidade Federal de Lavras (UFLA).

**Domínio:** reserva de laboratórios e equipamentos.

## Arquitetura

O back-end é um monólito modular com três contextos delimitados — Catálogo, Reserva e Notificação —
que serão extraídos como serviços ao longo do semestre. Cada contexto tem o próprio schema no
PostgreSQL e não lê o schema dos outros ([ADR 0004](docs/adr/0004-postgresql-com-schema-por-contexto.md)).

```mermaid
flowchart LR
    F[Front-end<br/>React + nginx] -->|/api| C[Catálogo]
    F -->|/api| R[Reserva]
    F -->|/api| N[Notificação]
    R -->|consulta síncrona| C
    R -->|grava reserva + evento<br/>na mesma transação| O[(reserva.outbox)]
    O -->|relay| B{{RabbitMQ<br/>reserva.eventos}}
    B -->|fila com DLQ| N
```

A Reserva não fala com o broker: grava o evento no Outbox junto com a reserva, e um *relay* o publica
no RabbitMQ. A Notificação consome os eventos de forma idempotente
([ADR 0005](docs/adr/0005-rabbitmq-com-outbox-transacional.md)). Se o RabbitMQ ou a Notificação
estiverem fora do ar, a reserva é confirmada normalmente e o aviso chega quando eles voltarem.

## Documentação

| Documento | Conteúdo |
| --- | --- |
| [docs/equipe.md](docs/equipe.md) | Integrantes, papéis e organização da equipe |
| [docs/visao-produto.md](docs/visao-produto.md) | Problema, público, contextos delimitados e a transação que os atravessa |
| [docs/adr/](docs/adr/) | Registros de decisão de arquitetura |
| [docs/adr/template/](docs/adr/template/template.md) | Modelo para novos ADRs |
| [docs/spec/](docs/spec/README.md) | Especificações de funcionalidade e o processo de SDD |

### Decisões registradas

- [ADR 0000](docs/adr/0000-registro-de-decisoes.md) — Registrar decisões de arquitetura como ADRs
- [ADR 0001](docs/adr/0001-stack-tecnologica.md) — TypeScript + React no front-end, Java + Spring Boot no back-end
- [ADR 0002](docs/adr/0002-ddd-no-backend.md) — Estruturar o back-end com Domain-Driven Design
- [ADR 0003](docs/adr/0003-spec-driven-development.md) — Adotar Spec Driven Development
- [ADR 0004](docs/adr/0004-postgresql-com-schema-por-contexto.md) — PostgreSQL, com um schema por contexto e acesso via JDBC
- [ADR 0005](docs/adr/0005-rabbitmq-com-outbox-transacional.md) — Eventos via RabbitMQ, com Outbox transacional e consumidor idempotente

### Especificações

- [SPEC 0001](docs/spec/0001-catalogo-de-recursos.md) — Catálogo de recursos
- [SPEC 0002](docs/spec/0002-solicitar-reserva.md) — Solicitar reserva
- [SPEC 0003](docs/spec/0003-notificacao-de-reservas.md) — Notificação de reservas

## Estrutura

```
.
├── backend/              API em Java 21 + Spring Boot 4 (Maven)
│   └── src/main/java/…/  um pacote por contexto: catalogo/, reserva/, notificacao/
├── frontend/             Aplicação web em TypeScript + React (Vite), servida por nginx no Docker
├── docs/                 Documentação do projeto, ADRs e especificações
├── docker-compose.yml    PostgreSQL, RabbitMQ, back-end e front-end
└── .env.example          Modelo das variáveis de ambiente (o .env não é versionado)
```

| Contexto | O que já faz |
| --- | --- |
| Catálogo | cadastro de recursos, estado operacional e elegibilidade por perfil |
| Reserva | solicitação, agenda, cancelamento, sem conflito nem estouro de limite sob concorrência |
| Notificação | aviso de reserva confirmada ou cancelada, histórico por destinatário |

## Pré-requisitos

- **Docker** com **Docker Compose** — o suficiente para subir o sistema inteiro.
- Para desenvolver fora do Docker: **JDK 21** (o Maven vem junto, via *wrapper* `./mvnw`) e
  **Node.js 22** ou superior. Os testes do back-end também precisam do Docker.

## Como rodar

### Tudo com Docker

```bash
cp .env.example .env         # e troque as senhas
docker compose up --build
```

| Endereço | O quê |
| --- | --- |
| <http://localhost:3000> | front-end |
| <http://localhost:8080/api/health> | API |
| <http://localhost:15672> | painel do RabbitMQ (usuário e senha do `.env`) |

Se a porta 5432 ou 5672 já estiver em uso na máquina, mude `DB_PORT` ou `RABBITMQ_PORT` no `.env`.
`docker compose down -v` apaga também os dados.

### Back-end

O back-end precisa do PostgreSQL e do RabbitMQ. Suba só os dois pelo Compose e rode a API na máquina;
as credenciais são lidas do `.env` da raiz:

```bash
docker compose up -d postgres rabbitmq
cd backend
./mvnw spring-boot:run       # sobe a API em http://localhost:8080
./mvnw verify                # build + testes (os de integração usam Testcontainers)
./mvnw checkstyle:check      # lint
```

As migrations do Flyway rodam na subida da aplicação, uma pasta por contexto em
`backend/src/main/resources/db/migration/`.

### Front-end

```bash
cd frontend
npm install
npm run dev                  # servidor de desenvolvimento
npm run build                # checagem de tipos + build de produção
npm run lint                 # lint
```

## Integração contínua

O workflow [`.github/workflows/ci.yml`](.github/workflows/ci.yml) roda a cada push e a cada Pull
Request, em três jobs paralelos:

| Job | Passos |
| --- | --- |
| **Back-end** | Checkstyle → `mvnw verify` (unitários e integração com PostgreSQL e RabbitMQ via Testcontainers) → publica o jar |
| **Front-end** | `npm ci` → oxlint → `tsc` + build do Vite → publica o bundle |
| **Docker Compose** | build das imagens → sobe o sistema esperando os *healthchecks* → teste de fumaça pela API |

`main` só recebe código via Pull Request com a CI verde.

## Licença

[GNU GPL v3](LICENSE).
