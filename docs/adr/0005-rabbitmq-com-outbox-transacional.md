# ADR 0005 — Publicar eventos entre contextos via RabbitMQ, com Outbox transacional e consumidor idempotente

- **Status:** Proposta
- **Data:** 2026-11-29
- **Decisores:** João Gherardi

## Contexto

A confirmação e o cancelamento de uma reserva precisam chegar à Notificação (passos 6 e 7 da
[visão de produto](../visao-produto.md)). A Notificação não pode estar no caminho síncrono da
reserva: se ela estiver fora do ar, a reserva continua válida, e o aviso é entregue depois.

O [ADR 0002](0002-ddd-no-backend.md) previa eventos de domínio publicados primeiro no mesmo processo
e depois em um broker. Como os contextos serão extraídos como serviços, publicar no mesmo processo
seria um passo intermediário descartado logo em seguida.

Dois problemas aparecem ao publicar em um broker:

- **Escrita dupla.** Gravar a reserva no banco e publicar o evento no broker são duas operações sem
  transação comum. Se a aplicação cair entre as duas, ou a reserva existe sem evento, ou o evento
  existe sem reserva.
- **Entrega repetida.** Broker e rede garantem, no máximo, entrega *pelo menos uma vez*. A mesma
  mensagem pode chegar mais de uma vez ao consumidor.

## Decisão

**Broker:** RabbitMQ 4.

Kafka e Redis Streams foram avaliados. Kafka exige mais memória e mais componentes para rodar
localmente, e o volume do sistema não justifica um log de eventos particionado. Redis Streams não
oferece *dead letter* nem roteamento por tópico prontos. O RabbitMQ tem as duas coisas, painel de
administração e integração direta com o Spring (Spring AMQP).

**Topologia:**

- Cada contexto que publica tem um *exchange* do tipo `topic`, durável, com o nome
  `<contexto>.eventos`. A Reserva publica em `reserva.eventos`, com as *routing keys*
  `reserva.confirmada` e `reserva.cancelada`.
- Cada contexto que consome declara a própria fila, durável, e a liga aos *exchanges* de interesse.
  A Notificação usa a fila `notificacao.eventos-de-reserva`, ligada a `reserva.eventos` por
  `reserva.#`.
- Toda fila de consumo tem uma *dead letter queue*. A mensagem que falha após as tentativas vai para
  ela, em vez de bloquear a fila ou ser descartada.

**Formato da mensagem:** corpo em JSON; `message_id` com o identificador único do evento; `type` com
o nome do evento (`ReservaConfirmada`, `ReservaCancelada`). Quem consome define as próprias classes
para ler a mensagem: não há classe compartilhada entre contextos, conforme o ADR 0002. O contrato é
o JSON, documentado na especificação de quem publica.

**Publicação — Outbox transacional:** o serviço de aplicação não fala com o broker. Ele grava o
evento em uma tabela `outbox` do schema do próprio contexto, na mesma transação que grava o
agregado. Um *relay* lê periodicamente os eventos ainda não publicados, com
`SELECT ... FOR UPDATE SKIP LOCKED`, envia ao RabbitMQ com *publisher confirms* e só então marca o
evento como publicado. Se o envio falhar, a transação do *relay* é desfeita e o evento é tentado de
novo no ciclo seguinte.

O resultado é entrega *pelo menos uma vez*: nenhum evento gravado se perde, mas um evento pode ser
publicado duas vezes (por exemplo, se o *relay* cair depois do envio e antes de marcar).

**Consumo — consumidor idempotente:** cada contexto que consome guarda, no próprio schema, os
`message_id` já processados. O processamento de uma mensagem ocorre em uma transação que primeiro
insere o `message_id` (`INSERT ... ON CONFLICT DO NOTHING`); se ele já existia, a mensagem é
reconhecida sem efeito. Se o processamento falhar, a transação inteira é desfeita, inclusive o
registro do `message_id`, e a mensagem é tentada de novo.

Polling no *relay* foi preferido a *Change Data Capture* (Debezium) por não exigir mais um
componente em execução. O custo é a latência do intervalo de polling, de 1 segundo.

## Consequências

- Uma reserva confirmada sempre gera o evento, mesmo que o broker esteja fora do ar no momento: o
  evento espera na tabela `outbox` até o broker voltar.
- A Notificação pode ficar fora do ar sem afetar a Reserva. As mensagens esperam na fila.
- Todo consumidor precisa ser idempotente. Isso vale para os próximos consumidores, não só para a
  Notificação.
- A ordem de entrega não é garantida entre eventos de reservas diferentes. Um consumidor que dependa
  de ordem precisa tratá-la.
- A tabela `outbox` cresce indefinidamente. A limpeza dos eventos publicados fica para quando o
  volume justificar.
- Rodar a aplicação passa a exigir um RabbitMQ, que o `docker-compose.yml` sobe.

## Referências

- Chris Richardson, *Microservices Patterns* (2018), cap. 3 — *Transactional Outbox* e *Idempotent
  Consumer*.
- <https://microservices.io/patterns/data/transactional-outbox.html>
