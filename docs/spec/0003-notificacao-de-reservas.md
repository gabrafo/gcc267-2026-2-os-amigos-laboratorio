# SPEC 0003 — Notificação de reservas

- **Status:** Rascunho
- **Data:** 2026-11-29
- **Autores:** João Gherardi
- **Contextos afetados:** Reserva (publica), Notificação (consome)

## Objetivo

Avisar o solicitante quando uma reserva dele é confirmada ou cancelada, sem que a Reserva dependa da
Notificação estar no ar, e manter o histórico dos avisos enviados.

## Decisões relacionadas

- [ADR 0002](../adr/0002-ddd-no-backend.md) — a Notificação tem modelo próprio e não importa classes
  da Reserva. Ela lê o JSON do evento com classes suas.
- [ADR 0003](../adr/0003-spec-driven-development.md) — esta especificação precede a implementação.
- [ADR 0004](../adr/0004-postgresql-com-schema-por-contexto.md) — as notificações e as mensagens já
  processadas ficam no schema `notificacao`; o Outbox, no schema `reserva`.
- [ADR 0005](../adr/0005-rabbitmq-com-outbox-transacional.md) — os eventos saem da Reserva pelo
  Outbox e chegam à Notificação pelo RabbitMQ, com entrega pelo menos uma vez e consumidor
  idempotente.
- [SPEC 0002](0002-solicitar-reserva.md) — define quando uma reserva é confirmada e cancelada.

## Escopo

Entra:

- Publicação dos eventos `ReservaConfirmada` e `ReservaCancelada` pela Reserva.
- Consumo dos dois eventos pela Notificação, com uma notificação por evento.
- Histórico de notificações de um destinatário, pela API.

Não entra:

- Envio real de e-mail. O canal de envio registra a mensagem no log da aplicação; um canal real
  substitui esse adaptador sem mudar o domínio.
- Preferência de canal por usuário, lembrete de início e cobrança de devolução.
- Aviso de cancelamento por manutenção: depende da compensação, tratada em especificação própria.
- Tela no front-end.

## Comportamento

### Fluxo principal

1. **[Reserva]** Ao confirmar ou cancelar uma reserva (SPEC 0002), o serviço grava a reserva e o
   evento correspondente na tabela `reserva.outbox`, na mesma transação.
2. **[Reserva]** O *relay* do Outbox, a cada 1 segundo, envia ao *exchange* `reserva.eventos` os
   eventos ainda não publicados, em ordem de gravação, e os marca como publicados após a confirmação
   do broker.
3. **[Reserva → Notificação, assíncrono]** O RabbitMQ entrega a mensagem na fila
   `notificacao.eventos-de-reserva`.
4. **[Notificação]** O consumidor registra o `message_id`. Se ele já tinha sido processado, a
   mensagem é reconhecida sem efeito.
5. **[Notificação]** O consumidor monta a mensagem, envia pelo canal e grava a notificação no
   histórico.

Os passos 4 e 5 ocorrem na mesma transação.

### Contrato dos eventos

*Exchange* `reserva.eventos` (`topic`). Propriedades da mensagem: `message_id` igual a `eventoId`,
`type` com o nome do evento, `content_type` `application/json`, entrega persistente.

| Evento | *Routing key* | Quando |
| --- | --- | --- |
| `ReservaConfirmada` | `reserva.confirmada` | a solicitação é aceita |
| `ReservaCancelada` | `reserva.cancelada` | o solicitante cancela |

Os dois eventos têm o mesmo corpo:

```json
{
  "eventoId": "uuid",
  "reservaId": "uuid",
  "recursoId": "uuid",
  "solicitante": "joao@estudante.ufla.br",
  "perfil": "DISCENTE",
  "inicio": "2026-10-20T14:00:00",
  "fim": "2026-10-20T16:00:00",
  "ocorridoEm": "2026-10-19T13:00:00Z"
}
```

`inicio` e `fim` estão no fuso do campus, sem fuso, como na SPEC 0002. `ocorridoEm` é um instante em
UTC. `solicitante` já vem normalizado (sem espaços nas pontas, em minúsculas). Campos novos podem
ser acrescentados; quem consome ignora os que não conhece.

### Notificação

O destinatário é o `solicitante` do evento. A mensagem segue o modelo:

| Evento | Mensagem |
| --- | --- |
| `ReservaConfirmada` | Sua reserva de 20/10/2026, das 14:00 às 16:00, foi confirmada. Reserva: `<reservaId>`. |
| `ReservaCancelada` | Sua reserva de 20/10/2026, das 14:00 às 16:00, foi cancelada. Reserva: `<reservaId>`. |

### API

| Método e caminho | Ação | Sucesso |
| --- | --- | --- |
| `GET /api/notificacoes?destinatario={texto}` | histórico do destinatário, da mais recente para a mais antiga | `200` |

Cada item tem `id`, `destinatario`, `tipo` (`RESERVA_CONFIRMADA` ou `RESERVA_CANCELADA`),
`mensagem`, `reservaId` e `enviadaEm`. O destinatário é comparado sem os espaços das pontas e sem
diferenciar maiúsculas de minúsculas, como o solicitante na SPEC 0002.

## Casos de borda e erro

| Situação | Comportamento |
| --- | --- |
| Broker fora do ar na confirmação | a reserva é confirmada normalmente; o evento espera no Outbox e é publicado quando o broker voltar |
| Notificação fora do ar | as mensagens esperam na fila e são processadas quando ela voltar |
| Mesma mensagem entregue duas vezes | uma única notificação |
| Falha no envio ou na gravação | a transação é desfeita e a mensagem é tentada de novo, até 3 vezes, com espera de 1 s e 2 s; depois vai para `notificacao.eventos-de-reserva.dlq` |
| Mensagem com `type` desconhecido | reconhecida e descartada, com registro no log |
| Mensagem com JSON inválido ou sem `message_id` | não gera notificação e, esgotadas as tentativas, vai para a *dead letter queue* |
| `GET /api/notificacoes` sem `destinatario` | `400` |

## Critérios de aceitação

- [ ] Dado uma reserva confirmada, então existe um evento `ReservaConfirmada` no Outbox gravado na
  mesma transação, e ele é marcado como publicado depois de enviado.
- [ ] Dado uma reserva recusada (conflito, limite ou recurso indisponível), então nenhum evento é
  gravado.
- [ ] Dado uma reserva cancelada, então é gravado um evento `ReservaCancelada`.
- [ ] Dado uma reserva confirmada, em até alguns segundos `GET /api/notificacoes?destinatario=...`
  devolve uma notificação `RESERVA_CONFIRMADA` com a mensagem do modelo.
- [ ] Dado a mesma mensagem entregue duas vezes, então existe uma única notificação.
- [ ] Dado `GET /api/notificacoes` sem `destinatario`, então a resposta é `400`.

## Questões em aberto

- A mensagem identifica a reserva pelo id, não pelo nome do recurso: nem a Reserva nem a
  Notificação conhecem o nome. Incluir o nome no evento exige que a Reserva o obtenha do Catálogo.
- Política de limpeza do Outbox e da tabela de mensagens processadas.
