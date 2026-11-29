# SPEC 0005 — Painel de ocupação

- **Status:** Rascunho
- **Data:** 2026-11-29
- **Autores:** João Gherardi
- **Contextos afetados:** Painel (consome eventos do Catálogo e da Reserva)

## Objetivo

Permitir que a coordenação veja, em uma consulta só, todos os recursos com o estado atual e a
ocupação dos próximos dias, mesmo com o Catálogo ou a Reserva fora do ar.

## Decisões relacionadas

- [ADR 0005](../adr/0005-rabbitmq-com-outbox-transacional.md) — consumo idempotente dos eventos.
- [ADR 0009](../adr/0009-read-model-de-ocupacao.md) — o Painel é um *read model* (CQRS) com banco
  próprio, alimentado por eventos.
- [SPEC 0003](0003-notificacao-de-reservas.md) e [SPEC 0004](0004-manutencao-cancela-reservas.md) —
  contratos dos eventos consumidos.

## Escopo

Entra:

- Consumo dos eventos de recurso do Catálogo e de `ReservaConfirmada` e `ReservaCancelada`.
- Consulta da ocupação pela API.

Não entra:

- Tela no front-end.
- Taxa de uso de semestres passados.

## Comportamento

### Atualização do read model

1. **[Painel]** A cada evento de recurso, grava os dados do recurso (nome, tipo, localização,
   capacidade e estado).
2. **[Painel]** A cada `ReservaConfirmada` ou `ReservaCancelada`, grava o recurso, o período e o estado
   da reserva.
3. Um evento com `ocorridoEm` anterior ao do último evento aplicado à mesma linha é ignorado.

### Consulta

`GET /api/painel/ocupacao` devolve todos os recursos conhecidos, em ordem alfabética de nome:

```json
[
  {
    "recursoId": "uuid",
    "nome": "Lab Redes",
    "tipo": "LABORATORIO",
    "localizacao": "DCC - sala 105",
    "estado": "DISPONIVEL",
    "reservasFuturas": 3,
    "proximaReserva": { "inicio": "2026-10-20T14:00:00", "fim": "2026-10-20T16:00:00" },
    "horasReservadasNos7Dias": 6.5
  }
]
```

- **reservasFuturas:** reservas Confirmadas cujo fim ainda não passou (inclui a que está em uso).
- **proximaReserva:** a de menor início entre as reservas futuras; `null` se não houver.
- **horasReservadasNos7Dias:** soma da duração das reservas Confirmadas que começam a partir de agora
  e nos próximos 7 dias.

"Agora" é calculado no fuso do campus, como na SPEC 0002.

## Casos de borda e erro

| Situação | Comportamento |
| --- | --- |
| Catálogo ou Reserva fora do ar | a consulta responde com os últimos dados recebidos |
| Reserva recebida antes do recurso | guardada; aparece na consulta quando o recurso chegar |
| `ReservaCancelada` recebida antes da `ReservaConfirmada` da mesma reserva | a reserva fica Cancelada |
| Mesmo evento entregue duas vezes | aplicado uma vez |

## Critérios de aceitação

- [ ] Dado um recurso cadastrado e duas reservas confirmadas para amanhã, de 2 h cada, então a consulta
  mostra `reservasFuturas` 2 e `horasReservadasNos7Dias` 4.
- [ ] Dado uma das reservas cancelada, então os valores passam a 1 e 2.
- [ ] Dado um recurso enviado para manutenção, então o estado mostrado é `EM_MANUTENCAO`.
- [ ] Dado um `ReservaCancelada` aplicado e, depois, a `ReservaConfirmada` mais antiga da mesma
  reserva, então a reserva continua Cancelada.
- [ ] Dado o Catálogo e a Reserva parados, então a consulta continua respondendo `200`.
