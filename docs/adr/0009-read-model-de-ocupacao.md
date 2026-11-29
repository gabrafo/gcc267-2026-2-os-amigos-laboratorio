# ADR 0009 — Montar a ocupação dos recursos em um read model próprio (CQRS), alimentado por eventos

- **Status:** Proposta
- **Data:** 2026-11-29
- **Decisores:** João Gherardi

## Contexto

A coordenação quer saber a ocupação dos recursos (ver [visão de produto](../visao-produto.md)): para
cada recurso, nome, tipo, localização e estado, que estão no Catálogo, junto com as reservas
futuras, que estão na Reserva.

Com os serviços separados ([ADR 0006](0006-servicos-independentes-com-gateway.md)), não há *join*
entre os dois bancos. Montar a tela na hora da consulta exigiria chamar os dois serviços e cruzar os
dados em memória; a tela ficaria lenta e indisponível sempre que qualquer um deles estivesse fora.

O [ADR 0002](0002-ddd-no-backend.md) registrou que CQRS não seria adotado "por ora".

## Decisão

Adotar CQRS para a ocupação, revendo o ADR 0002 nesse ponto.

Um serviço novo, o **Painel**, mantém um *read model* em banco próprio. Ele consome os eventos do
Catálogo e da Reserva e grava uma cópia dos dados de que a tela precisa:

- `painel.recurso`: o estado atual de cada recurso, a partir dos eventos de recurso do Catálogo, que
  carregam os dados completos do recurso;
- `painel.reserva`: o período e o estado de cada reserva, a partir de `ReservaConfirmada` e
  `ReservaCancelada`.

A consulta `GET /api/painel/ocupacao` lê só o banco do Painel.

**Ordem dos eventos:** eventos de produtores diferentes podem chegar fora de ordem. Cada linha guarda
o instante do evento que a gerou (`ocorridoEm`), e um evento mais antigo que o já aplicado é
ignorado. Uma reserva de um recurso ainda desconhecido é guardada assim mesmo, e aparece quando o
recurso chegar.

O consumo é idempotente, como em todos os consumidores
([ADR 0005](0005-rabbitmq-com-outbox-transacional.md)).

Os serviços de escrita não mudam: o Catálogo e a Reserva continuam sendo a fonte da verdade, e o
Painel só lê eventos.

**Event Sourcing não foi adotado.** O estado atual de cada agregado continua gravado diretamente, e
os eventos são só a forma de comunicação. Guardar os agregados como sequência de eventos mudaria
todo o código de persistência sem um requisito que pedisse o histórico completo.

## Consequências

- A tela de ocupação responde com o Catálogo ou a Reserva fora do ar, com os últimos dados
  recebidos.
- A ocupação é eventualmente consistente: uma reserva aparece no Painel alguns segundos depois de
  confirmada.
- Os dados de recurso e de reserva ficam duplicados no banco do Painel.
- Os eventos de recurso do Catálogo passam a carregar os dados completos do recurso, e não só o
  identificador, para que o Painel não precise consultá-lo.
- O Painel só conhece os eventos publicados depois que ele passou a existir. Reconstruir o *read
  model* do zero exigiria republicar os eventos guardados nos Outbox, o que ainda não é feito.

## Referências

- Martin Fowler, *CQRS* — <https://martinfowler.com/bliki/CQRS.html>
- Chris Richardson, *Microservices Patterns* (2018), cap. 7 — *CQRS*.
