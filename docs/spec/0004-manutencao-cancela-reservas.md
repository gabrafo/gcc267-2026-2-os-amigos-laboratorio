# SPEC 0004 — Manutenção cancela as reservas do recurso

- **Status:** Rascunho
- **Data:** 2026-11-29
- **Autores:** João Gherardi
- **Contextos afetados:** Catálogo, Reserva, Notificação

## Objetivo

Quando o(a) técnico(a) envia um recurso para manutenção, cancelar as reservas futuras do recurso e
avisar os solicitantes. Se o recurso estiver em uso naquele momento, desfazer o envio para
manutenção.

## Decisões relacionadas

- [ADR 0005](../adr/0005-rabbitmq-com-outbox-transacional.md) — todos os eventos saem pelo Outbox e
  são consumidos de forma idempotente.
- [ADR 0006](../adr/0006-servicos-independentes-com-gateway.md) — cada contexto é um serviço com banco
  próprio; não há transação entre eles.
- [ADR 0008](../adr/0008-saga-coreografada-de-manutencao.md) — o fluxo é uma SAGA coreografada, com
  compensação no Catálogo.
- [SPEC 0001](0001-catalogo-de-recursos.md) — estados do recurso e transições.
- [SPEC 0002](0002-solicitar-reserva.md) — ciclo de vida da reserva.
- [SPEC 0003](0003-notificacao-de-reservas.md) — formato das notificações.

## Escopo

Entra:

- Eventos de recurso do Catálogo, publicados a cada mudança.
- Cancelamento das reservas futuras pela Reserva, com motivo.
- Recusa da manutenção quando o recurso está em uso, e a compensação no Catálogo.
- Mensagem própria para a reserva cancelada por manutenção.

Não entra:

- Dar baixa em um recurso não cancela reservas. Fica para especificação própria.
- Aviso ao técnico quando a manutenção é revertida: não há identificação do técnico. A tela do
  catálogo mostra o recurso de volta a Disponível.

## Comportamento

### Fluxo principal

```mermaid
sequenceDiagram
    autonumber
    actor T as Técnico(a)
    participant C as Catálogo
    participant R as Reserva
    participant N as Notificação

    T->>C: POST /api/catalogo/recursos/{id}/manutencao
    C->>C: recurso Em manutenção + evento no Outbox
    C-->>T: 200, estado EM_MANUTENCAO
    C-)R: RecursoEnviadoParaManutencao
    alt nenhuma reserva em uso
        R->>R: cancela as reservas futuras do recurso
        R-)N: ReservaCancelada (motivo MANUTENCAO), uma por reserva
        N->>N: avisa cada solicitante
    else há reserva em uso
        R-)C: ManutencaoRecusada
        C->>C: compensação: recurso volta para Disponível
    end
```

1. **[Catálogo]** O recurso passa para Em manutenção (SPEC 0001), e o evento
   `RecursoEnviadoParaManutencao` é gravado no Outbox na mesma transação. A partir daqui o recurso
   deixa de ser reservável.
2. **[Catálogo → Reserva, assíncrono]** A Reserva recebe o evento e, em uma transação, trava a agenda
   do recurso e examina as reservas dele, no momento do processamento:
   - **Reserva em uso** é uma reserva Confirmada cujo início já passou e cujo fim ainda não passou.
     Se houver uma, nada é cancelado e o evento `ManutencaoRecusada` é publicado.
   - Caso contrário, toda reserva Confirmada cujo início ainda não passou passa para Cancelada, e um
     `ReservaCancelada` com `motivo` `MANUTENCAO` é publicado para cada uma.
3. **[Reserva → Catálogo, assíncrono]** Ao receber `ManutencaoRecusada`, o Catálogo, se o recurso
   ainda estiver Em manutenção, o devolve a Disponível (compensação) e publica `ManutencaoRevertida`.
   Se o recurso já tiver mudado de estado (liberado ou baixado pelo técnico nesse meio-tempo), nada
   é feito.
4. **[Reserva → Notificação, assíncrono]** Cada `ReservaCancelada` com motivo `MANUTENCAO` gera uma
   notificação do tipo `RESERVA_CANCELADA_POR_MANUTENCAO`.

Reservas Canceladas e reservas que já terminaram não são alteradas.

### Eventos do Catálogo

*Exchange* `catalogo.eventos` (`topic`). Propriedades da mensagem como na SPEC 0003.

| Evento | *Routing key* | Quando |
| --- | --- | --- |
| `RecursoCadastrado` | `catalogo.recurso-cadastrado` | cadastro |
| `RecursoEnviadoParaManutencao` | `catalogo.recurso-enviado-para-manutencao` | envio para manutenção |
| `RecursoLiberado` | `catalogo.recurso-liberado` | liberação pelo técnico |
| `RecursoBaixado` | `catalogo.recurso-baixado` | baixa |
| `ManutencaoRevertida` | `catalogo.manutencao-revertida` | compensação da SAGA |

Todos têm o mesmo corpo, com os dados do recurso depois da mudança:

```json
{
  "eventoId": "uuid",
  "recursoId": "uuid",
  "nome": "Lab Redes",
  "tipo": "LABORATORIO",
  "localizacao": "DCC - sala 105",
  "capacidade": 30,
  "estado": "EM_MANUTENCAO",
  "ocorridoEm": "2026-10-19T13:00:00Z"
}
```

### Eventos novos e alterados da Reserva

| Evento | *Routing key* | Corpo |
| --- | --- | --- |
| `ManutencaoRecusada` | `reserva.manutencao-recusada` | `eventoId`, `recursoId`, `reservaEmUsoId`, `ocorridoEm` |
| `ReservaCancelada` | `reserva.cancelada` | o da SPEC 0003, mais `motivo`: `SOLICITANTE` ou `MANUTENCAO` |

### Notificação

| Tipo | Mensagem |
| --- | --- |
| `RESERVA_CANCELADA_POR_MANUTENCAO` | Sua reserva de 20/10/2026, das 14:00 às 16:00, foi cancelada porque o recurso entrou em manutenção. Reserva: `<reservaId>`. |

`ReservaCancelada` sem `motivo` (publicado antes desta especificação) é tratado como `SOLICITANTE`.

## Casos de borda e erro

| Situação | Comportamento |
| --- | --- |
| Reserva fora do ar durante a manutenção | o evento espera na fila; as reservas são canceladas quando ela voltar |
| Mesmo evento entregue duas vezes | as reservas são canceladas uma vez só; um único `ManutencaoRecusada` |
| Recurso sem reservas futuras | nada é cancelado; a manutenção segue |
| Técnico libera o recurso antes de a Reserva processar o evento | as reservas futuras são canceladas assim mesmo: o envio para manutenção aconteceu |
| `ManutencaoRecusada` de um recurso que não está mais Em manutenção | ignorado, com registro no log |
| Reserva confirmada com consulta ao Catálogo feita um instante antes do passo 1 | pode ficar confirmada; ver questões em aberto |

## Critérios de aceitação

- [ ] Dado um recurso com duas reservas futuras, quando enviado para manutenção, então as duas ficam
  Canceladas e os dois solicitantes recebem a notificação de cancelamento por manutenção.
- [ ] Dado um recurso com uma reserva em uso, quando enviado para manutenção, então nenhuma reserva é
  cancelada e o recurso volta a Disponível.
- [ ] Dado uma reserva futura e uma reserva já encerrada do mesmo recurso, quando enviado para
  manutenção, então só a futura é cancelada.
- [ ] Dado o mesmo `RecursoEnviadoParaManutencao` entregue duas vezes, então cada reserva gera um único
  `ReservaCancelada`.
- [ ] Dado um `ManutencaoRecusada` de um recurso já liberado pelo técnico, então o estado não muda.
- [ ] Toda mudança de estado de um recurso publica o evento correspondente, com os dados do recurso.

## Questões em aberto

- Janela de concorrência: uma solicitação que consultou o Catálogo antes do passo 1 e confirmou a
  reserva depois do passo 2 não é cancelada. Fechar a janela exigiria que a Reserva guardasse o
  estado dos recursos a partir dos eventos do Catálogo.
- Efeito da baixa sobre as reservas existentes.
