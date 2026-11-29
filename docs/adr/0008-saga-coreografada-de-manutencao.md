# ADR 0008 — Coordenar o envio de um recurso para manutenção com uma SAGA coreografada

- **Status:** Proposta
- **Data:** 2026-11-29
- **Decisores:** João Gherardi

## Contexto

Quando o(a) técnico(a) envia um recurso para manutenção, três contextos precisam mudar:

1. o **Catálogo** marca o recurso como em manutenção, para que ele deixe de ser reservável;
2. a **Reserva** cancela as reservas futuras do recurso;
3. a **Notificação** avisa quem tinha reserva.

Cada contexto tem o próprio banco ([ADR 0006](0006-servicos-independentes-com-gateway.md)), então não
existe transação que englobe os três passos. Além disso, o passo 2 pode falhar por uma regra de
negócio: se o recurso estiver **em uso naquele momento** (uma reserva confirmada já começou e não
terminou), não faz sentido enviá-lo para manutenção, e o passo 1 precisa ser desfeito.

## Decisão

Coordenar o fluxo com uma **SAGA coreografada**: cada serviço reage aos eventos dos outros, sem um
componente central. O comportamento completo está na
[SPEC 0004](../spec/0004-manutencao-cancela-reservas.md).

| Passo | Serviço | Transação local | Evento publicado |
| --- | --- | --- | --- |
| 1 | Catálogo | recurso vai para Em manutenção | `RecursoEnviadoParaManutencao` |
| 2a | Reserva | sem reserva em uso: cancela as reservas futuras do recurso | um `ReservaCancelada` por reserva, com motivo `MANUTENCAO` |
| 2b | Reserva | com reserva em uso: não cancela nada | `ManutencaoRecusada` |
| 3 | Catálogo | **compensação** do passo 1: recurso volta para Disponível | `ManutencaoRevertida` |
| 4 | Notificação | avisa cada solicitante afetado | — |

O passo 1 já impede reservas novas do recurso enquanto a SAGA está em andamento, porque o Catálogo
deixa de considerá-lo reservável. Se a compensação ocorrer, o recurso volta a ser reservável.

Todos os eventos saem pelo Outbox e são consumidos de forma idempotente
([ADR 0005](0005-rabbitmq-com-outbox-transacional.md)).

### Por que coreografada

A alternativa era uma SAGA **orquestrada**: um componente que envia comandos a cada serviço e guarda
o estado da SAGA. Ela deixa o fluxo explícito em um só lugar e é mais fácil de testar isoladamente.

A coreografia foi escolhida porque:

- a SAGA tem poucos passos e um só caminho de falha;
- os serviços já publicam e consomem eventos pelo Outbox; a coreografia reaproveita essa
  infraestrutura, enquanto a orquestração exigiria canais de comando, respostas e uma máquina de
  estados persistida;
- nenhum serviço novo vira dependência central do fluxo.

O custo é que nenhum serviço conhece o fluxo inteiro. Para compensar, ele está descrito na SPEC 0004
e é exercitado por um teste de ponta a ponta na CI, inclusive no caminho de falha.

Se surgirem SAGAs com mais passos ou mais caminhos de falha, a escolha deve ser revista.

## Consequências

- O envio para manutenção responde na hora ao técnico, e os passos seguintes acontecem em segundos,
  de forma assíncrona. A tela pode mostrar o recurso em manutenção e, logo depois, de volta a
  Disponível, se a SAGA for compensada.
- Se a Reserva estiver fora do ar, o evento espera na fila e a SAGA continua quando ela voltar.
- Uma reserva que tenha consultado o Catálogo um instante antes do passo 1 e seja confirmada logo
  depois do passo 2 não é cancelada. A janela é de milissegundos e está registrada na SPEC 0004.
- Dar baixa em um recurso não dispara esta SAGA.

## Referências

- Chris Richardson, *Microservices Patterns* (2018), cap. 4 — *Sagas*.
- <https://microservices.io/patterns/data/saga.html>
