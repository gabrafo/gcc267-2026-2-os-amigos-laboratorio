# ADR 0006 — Extrair os contextos em serviços implantáveis separadamente, atrás de um API Gateway

- **Status:** Proposta
- **Data:** 2026-11-29
- **Decisores:** João Gherardi

## Contexto

Os três contextos — Catálogo, Reserva e Notificação — estão em uma única aplicação, com um schema
por contexto no mesmo PostgreSQL ([ADR 0004](0004-postgresql-com-schema-por-contexto.md)) e eventos
via RabbitMQ ([ADR 0005](0005-rabbitmq-com-outbox-transacional.md)). As fronteiras já estão
separadas: a Reserva só conhece o Catálogo por uma porta (`ConsultaCatalogo`), e a Notificação só
conhece a Reserva pelo JSON dos eventos.

Enquanto forem um processo só, os contextos caem juntos, sobem juntos e compartilham o banco. O
objetivo do projeto é um sistema em que um serviço possa cair sem derrubar os outros.

O front-end conhece um único endereço, `/api`. Com vários serviços, alguém precisa decidir para qual
deles vai cada requisição.

## Decisão

### Um serviço por contexto

O back-end passa a ser um projeto Maven multi-módulo. Cada contexto vira uma aplicação Spring Boot
própria, com imagem Docker própria:

| Módulo | Serviço | Banco |
| --- | --- | --- |
| `catalogo` | Catálogo | `postgres-catalogo` |
| `reserva` | Reserva | `postgres-reserva` |
| `notificacao` | Notificação | `postgres-notificacao` |
| `painel` | Painel de ocupação ([ADR 0009](0009-read-model-de-ocupacao.md)) | `postgres-painel` |

**Database per Service:** cada serviço tem um container PostgreSQL próprio, com credenciais
próprias. Nenhum serviço conhece o endereço do banco de outro. O schema de cada contexto
(`catalogo`, `reserva`, `notificacao`) continua o mesmo; o que muda é o servidor. Cada serviço tem o
próprio histórico do Flyway, e as migrations foram renumeradas a partir de V1 em cada um.

**Comunicação:** a Reserva consulta o Catálogo por HTTP (`GET
/api/catalogo/recursos/{id}/elegibilidade`), no lugar da chamada dentro do processo. A resiliência
dessa chamada está no [ADR 0007](0007-resiliencia-na-consulta-ao-catalogo.md). Todo o resto é por
evento, no RabbitMQ.

### Chassi

O módulo `chassi` é uma biblioteca, não um serviço. Guarda o código técnico que todos os serviços
precisariam repetir, no padrão *Microservice Chassis*:

- o Outbox (gravação e *relay*), parametrizado pela tabela e pelo exchange de cada serviço;
- o registro de mensagens processadas, do consumidor idempotente;
- o *correlation-id*.

O chassi não tem classe de domínio. A regra do [ADR 0002](0002-ddd-no-backend.md) continua valendo:
não há modelo compartilhado entre contextos, e cada serviço lê os eventos dos outros com classes
próprias.

### API Gateway

Um container nginx, `gateway`, é a única porta de entrada da API. Ele roteia pelo prefixo do caminho:

| Prefixo | Serviço |
| --- | --- |
| `/api/catalogo/` | Catálogo |
| `/api/reservas` | Reserva |
| `/api/notificacoes` | Notificação |
| `/api/painel/` | Painel |

O front-end continua falando só com `/api`. Os serviços não expõem porta na máquina; só o gateway
(8080) e o front-end (3000).

Spring Cloud Gateway foi avaliado e recusado: seria mais uma aplicação Java, com o consumo de memória
de uma, e a compatibilidade da versão do Spring Cloud com o Spring Boot 4.1 ainda é recente. O
roteamento por prefixo não precisa de mais que o nginx, que o projeto já usa no front-end.

### Correlation-id

Toda requisição recebe um identificador no cabeçalho `X-Correlation-Id`, criado pelo gateway quando
o cliente não envia um. Os serviços colocam o identificador no log de cada linha, o repassam nas
chamadas HTTP, o gravam no Outbox e o enviam na propriedade `correlation_id` das mensagens. Quem
consome uma mensagem volta a usar o mesmo identificador. Assim, uma busca no log por um
identificador mostra o caminho inteiro de uma solicitação, inclusive o que aconteceu depois por
evento.

## Consequências

- Um serviço pode cair sem derrubar os outros. A Notificação e o Painel ficam fora do caminho da
  reserva; o efeito da queda do Catálogo está no ADR 0007.
- Cada serviço pode ser implantado sozinho, e o Docker Compose sobe todos.
- O consumo de memória cresce: quatro JVMs e quatro PostgreSQL. O Compose inteiro cabe nos 8 GB
  pedidos pela disciplina.
- Não há mais transação entre contextos. O que antes podia ser feito em uma transação só passa a
  exigir SAGA ([ADR 0008](0008-saga-coreografada-de-manutencao.md)).
- Uma mudança no chassi exige recompilar todos os serviços.
- Os testes de cada serviço não sobem os outros: a Reserva testa contra um Catálogo simulado. O fluxo
  entre serviços é testado de ponta a ponta na CI, contra o Compose.

## Referências

- Chris Richardson, *Microservices Patterns* (2018) — *Database per Service*, *API Gateway* e
  *Microservice Chassis*.
- Sam Newman, *Monolith to Microservices* (2019), cap. 3.
