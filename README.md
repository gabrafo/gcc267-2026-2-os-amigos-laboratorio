# gcc267-2026-2-os-amigos-laboratorio

[![CI](https://github.com/gabrafo/gcc267-2026-2-os-amigos-laboratorio/actions/workflows/ci.yml/badge.svg)](https://github.com/gabrafo/gcc267-2026-2-os-amigos-laboratorio/actions/workflows/ci.yml)

Repositório para a disciplina Projeto Integrador I (GCC267) do curso de Sistemas de Informação da
Universidade Federal de Lavras (UFLA).

**Domínio:** reserva de laboratórios e equipamentos.

## Arquitetura

Cada contexto delimitado é um serviço, com banco próprio, atrás de um API Gateway
([ADR 0006](docs/adr/0006-servicos-independentes-com-gateway.md)). Os serviços conversam por eventos
no RabbitMQ; a única chamada síncrona é a da Reserva ao Catálogo.

```mermaid
flowchart LR
    F[Front-end<br/>React + nginx] -->|/api| G[API Gateway<br/>nginx]
    G -->|/api/catalogo| C[Catálogo]
    G -->|/api/reservas| R[Reserva]
    G -->|/api/notificacoes| N[Notificação]
    G -->|/api/painel| P[Painel]
    R -->|HTTP com timeout, retry<br/>e circuit breaker| C
    C --- DC[(catalogo)]
    R --- DR[(reserva)]
    N --- DN[(notificacao)]
    P --- DP[(painel)]
    C -->|Outbox| B{{RabbitMQ}}
    R -->|Outbox| B
    B -->|ManutencaoRecusada| C
    B -->|RecursoEnviadoParaManutencao| R
    B -->|ReservaConfirmada / Cancelada| N
    B -->|eventos de recurso e de reserva| P
```

| Serviço | Responsabilidade |
| --- | --- |
| **Catálogo** | recursos, estado operacional e elegibilidade por perfil |
| **Reserva** | solicitação, agenda e cancelamento, sem conflito nem estouro de limite sob concorrência |
| **Notificação** | avisos de reserva confirmada, cancelada e cancelada por manutenção, com histórico |
| **Painel** | ocupação dos recursos, montada a partir dos eventos (CQRS) |

Os padrões, e onde estão:

| Padrão | Onde | Decisão |
| --- | --- | --- |
| *Database per Service* | um PostgreSQL por serviço | [ADR 0006](docs/adr/0006-servicos-independentes-com-gateway.md) |
| API Gateway | `gateway/nginx.conf` | [ADR 0006](docs/adr/0006-servicos-independentes-com-gateway.md) |
| Outbox transacional e consumidor idempotente | módulo `chassi`, usado por todos os serviços | [ADR 0005](docs/adr/0005-rabbitmq-com-outbox-transacional.md) |
| *Timeout*, *retry* e *circuit breaker* | `ConsultaCatalogoHttp`, na Reserva | [ADR 0007](docs/adr/0007-resiliencia-na-consulta-ao-catalogo.md) |
| SAGA coreografada com compensação | manutenção cancela reservas; recurso em uso desfaz a manutenção | [ADR 0008](docs/adr/0008-saga-coreografada-de-manutencao.md) |
| CQRS (*read model*) | serviço Painel | [ADR 0009](docs/adr/0009-read-model-de-ocupacao.md) |
| *Correlation-id* | gateway, chassi e o log de todos os serviços | [ADR 0006](docs/adr/0006-servicos-independentes-com-gateway.md) |

**Quando um serviço cai**, o sistema degrada em vez de parar: com o Catálogo fora, novas reservas são
recusadas com `503` e uma mensagem clara, e todo o resto (agenda, cancelamento, notificações, painel)
continua respondendo. Com a Notificação, o Painel ou o RabbitMQ fora, as reservas seguem normalmente e
os eventos são entregues quando eles voltam.

## Telas

O front-end (<http://localhost:3000>) tem quatro telas:

| Tela | O que mostra |
| --- | --- |
| **Painel** | ocupação de cada recurso nos próximos 7 dias, a partir do *read model* (CQRS); atualiza sozinho |
| **Catálogo** | cadastro, busca e filtros dos recursos; enviar para manutenção dispara a SAGA |
| **Reservas** | nova reserva, agenda do recurso e as reservas de quem está usando, com cancelamento |
| **Notificações** | avisos de reserva confirmada, cancelada ou cancelada por manutenção; atualiza sozinho |

As telas seguem o tema claro ou escuro do sistema, funcionam no celular e reduzem as animações para
quem pede menos movimento nas configurações de acessibilidade.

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
- [ADR 0006](docs/adr/0006-servicos-independentes-com-gateway.md) — Um serviço por contexto, banco por serviço, API Gateway, chassi e correlation-id
- [ADR 0007](docs/adr/0007-resiliencia-na-consulta-ao-catalogo.md) — *Timeout*, *retry* e *circuit breaker* na consulta ao Catálogo; `503` quando ele está fora
- [ADR 0008](docs/adr/0008-saga-coreografada-de-manutencao.md) — SAGA coreografada para enviar um recurso para manutenção
- [ADR 0009](docs/adr/0009-read-model-de-ocupacao.md) — *Read model* de ocupação (CQRS) alimentado por eventos
- [ADR 0010](docs/adr/0010-kubernetes-local-com-kind.md) — Rodar o sistema também em um cluster Kubernetes local, com kind

### Especificações

- [SPEC 0001](docs/spec/0001-catalogo-de-recursos.md) — Catálogo de recursos
- [SPEC 0002](docs/spec/0002-solicitar-reserva.md) — Solicitar reserva
- [SPEC 0003](docs/spec/0003-notificacao-de-reservas.md) — Notificação de reservas
- [SPEC 0004](docs/spec/0004-manutencao-cancela-reservas.md) — Manutenção cancela as reservas do recurso (SAGA)
- [SPEC 0005](docs/spec/0005-painel-de-ocupacao.md) — Painel de ocupação

## Estrutura

```
.
├── backend/              Projeto Maven multi-módulo, Java 21 + Spring Boot 4
│   ├── chassi/           código técnico comum: Outbox, consumidor idempotente, correlation-id
│   ├── catalogo/         serviço de Catálogo (porta 8081)
│   ├── reserva/          serviço de Reserva (porta 8082)
│   ├── notificacao/      serviço de Notificação (porta 8083)
│   ├── painel/           serviço do Painel de ocupação (porta 8084)
│   └── Dockerfile        uma imagem por serviço: --build-arg SERVICO=<modulo>
├── gateway/              API Gateway (nginx): configuração e Dockerfile
├── frontend/             Aplicação web em TypeScript + React (Vite), servida por nginx no Docker
├── k8s/                  manifestos do cluster Kubernetes local (kind + Kustomize)
├── scripts/              subida e remoção do cluster e teste de ponta a ponta
├── docs/                 Documentação do projeto, ADRs e especificações
├── docker-compose.yml    os quatro serviços, um PostgreSQL para cada, RabbitMQ, gateway e front-end
└── .env.example          Modelo das variáveis de ambiente (o .env não é versionado)
```

## Pré-requisitos

- **Docker** com **Docker Compose** — o suficiente para subir o sistema inteiro.
- Para subir no Kubernetes: **kind** e **kubectl**, além do Docker.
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
| <http://localhost:8080/api/health> | API Gateway |
| <http://localhost:15672> | painel do RabbitMQ (usuário e senha do `.env`) |

Os serviços não expõem porta na máquina: a API só é acessível pelo gateway. Os bancos expõem as
portas 5441 a 5444 e o RabbitMQ a 5672; se alguma já estiver em uso, mude-a no `.env`.
`docker compose down -v` apaga também os dados.

Com o sistema no ar, o teste de ponta a ponta exercita os fluxos entre serviços, inclusive a SAGA e a
queda do Catálogo (precisa de `curl` e `jq`):

```bash
scripts/teste-ponta-a-ponta.sh
```

### No Kubernetes (kind)

O mesmo sistema, com as mesmas imagens, em um cluster local de um nó
([ADR 0010](docs/adr/0010-kubernetes-local-com-kind.md)). O Compose usa as mesmas portas na máquina:
derrube-o antes (`docker compose down`).

```bash
cp .env.example .env                      # se ainda não existir; o cluster usa as mesmas credenciais
scripts/cluster-subir.sh                  # cria o cluster, constrói e carrega as imagens, aplica k8s/
AMBIENTE=k8s scripts/teste-ponta-a-ponta.sh
scripts/cluster-derrubar.sh               # apaga o cluster e os dados
```

Os endereços são os mesmos do Compose (3000, 8080 e 15672). O script pode ser rodado de novo depois
de uma mudança no código: ele reconstrói as imagens e reinicia os serviços.

```mermaid
flowchart TB
    M[Máquina<br/>localhost:3000, :8080, :15672] -->|extraPortMappings do kind| NP

    subgraph NO[Nó do kind]
        subgraph NS[namespace laboratorio]
            NP[Services NodePort<br/>frontend, gateway, rabbitmq-gerenciamento]
            NP --> FD[Deployment frontend]
            NP --> GD[Deployment gateway]
            FD -->|gateway.laboratorio.svc.cluster.local| GD
            GD -->|Service ClusterIP| SV[Deployments<br/>catalogo, reserva, notificacao, painel]
            SV -->|Service headless| PG[StatefulSets<br/>postgres-catalogo, -reserva, -notificacao, -painel]
            SV -->|Service headless| RB[StatefulSet rabbitmq]
            PG --- PVC[(PersistentVolumeClaim<br/>um por StatefulSet)]
            RB --- PVC
            SE["Secret credenciais<br/>gerado do .env"] -.->|secretKeyRef| SV
            SE -.-> PG
            SE -.-> RB
        end
    end
```

| Recurso do Kubernetes | Uso |
| --- | --- |
| `Deployment` | serviços, gateway e front-end, que não guardam estado |
| `StatefulSet` + `PersistentVolumeClaim` | PostgreSQL e RabbitMQ: nome de pod estável e volume que sobrevive ao pod |
| `Service` | nome estável para cada componente; `NodePort` nos três expostos na máquina |
| `Secret` | credenciais, geradas do `.env` pelo script de subida |
| *probes* | `startupProbe`, `readinessProbe` e `livenessProbe` nos serviços, a partir do Actuator |
| `initContainer` | espera o banco e o RabbitMQ antes de subir cada serviço, no lugar do `depends_on` |

```bash
kubectl --context kind-laboratorio -n laboratorio get pods     # estado dos pods
kubectl --context kind-laboratorio -n laboratorio logs deployment/reserva
```

### Back-end

```bash
cd backend
./mvnw verify                # build + testes de todos os serviços (os de integração usam Testcontainers)
./mvnw checkstyle:check      # lint
./mvnw -pl reserva -am verify  # só um serviço, e os módulos de que ele depende
```

Para rodar um serviço fora do Docker, suba o banco dele e o RabbitMQ pelo Compose. As credenciais são
lidas do `.env` da raiz, e o serviço atende direto na porta dele, sem passar pelo gateway:

```bash
docker compose up -d postgres-catalogo rabbitmq
cd backend
./mvnw install -DskipTests   # instala o chassi, de que os serviços dependem
./mvnw -pl catalogo spring-boot:run
```

As migrations do Flyway de cada serviço ficam em `backend/<servico>/src/main/resources/db/migration/`
e rodam na subida.

### Front-end

```bash
cd frontend
npm install
npm run dev                  # servidor de desenvolvimento; /api vai para o gateway do Compose (8080)
npm run build                # checagem de tipos + build de produção
npm run lint                 # lint
npm test                     # testes (Vitest, sem precisar da API)
npm run cobertura            # testes com relatório de cobertura em coverage/
```

## Integração contínua

O workflow [`.github/workflows/ci.yml`](.github/workflows/ci.yml) roda a cada push e a cada Pull
Request, em quatro jobs paralelos:

| Job | Passos |
| --- | --- |
| **Back-end** | Checkstyle → `mvnw verify` de todos os módulos (unitários e integração com PostgreSQL e RabbitMQ via Testcontainers, com cobertura pelo JaCoCo) → análise no SonarCloud → publica os jars |
| **Front-end** | `npm ci` → oxlint → `tsc` + build do Vite → testes com cobertura (Vitest) → análise no SonarCloud → publica o bundle |
| **Docker Compose** | build das imagens → sobe o sistema esperando os *healthchecks* → teste de fumaça → [teste de ponta a ponta](scripts/teste-ponta-a-ponta.sh) |
| **Kubernetes (kind)** | [`cluster-subir.sh`](scripts/cluster-subir.sh) → teste de fumaça → teste de ponta a ponta com `AMBIENTE=k8s` |

`main` só recebe código via Pull Request com a CI verde.

### SonarCloud

O repositório tem dois projetos no SonarCloud, na organização `gabrafo`: o do back-end
(`gabrafo_gcc267-laboratorio-backend`, configurado em [`backend/pom.xml`](backend/pom.xml)) e o do
front-end (`gabrafo_gcc267-laboratorio-frontend`, em
[`frontend/sonar-project.properties`](frontend/sonar-project.properties)). A análise do back-end usa o
plugin do Maven, que lê as classes compiladas e a cobertura gerada pelo `verify`. A do front-end usa a
action `SonarSource/sonarqube-scan-action`.

Os dois jobs precisam do *secret* `SONAR_TOKEN` no repositório. Nos dois projetos, a *Automatic
Analysis* do SonarCloud fica desligada, porque a análise roda na CI.

## Licença

[GNU GPL v3](LICENSE).
