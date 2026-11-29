# ADR 0007 — Proteger a consulta ao Catálogo com timeout, retry e circuit breaker, e recusar a solicitação quando ele estiver fora

- **Status:** Proposta
- **Data:** 2026-11-29
- **Decisores:** João Gherardi

## Contexto

Com os serviços separados ([ADR 0006](0006-servicos-independentes-com-gateway.md)), o passo 3 da
[SPEC 0002](../spec/0002-solicitar-reserva.md) — perguntar ao Catálogo se o recurso é reservável —
passa a ser uma chamada HTTP. A rede e o Catálogo podem falhar.

Sem proteção, uma chamada a um Catálogo lento prende uma *thread* da Reserva até o *timeout* padrão,
que pode ser de minutos. Com várias solicitações, a Reserva inteira fica sem *threads* e cai junto
com o Catálogo, inclusive para operações que não dependem dele, como consultar a agenda e cancelar.

A [visão de produto](../visao-produto.md) e a SPEC 0002 deixaram em aberto o que fazer com a
solicitação quando o Catálogo estiver fora: recusá-la ou aceitá-la em estado provisório.

## Decisão

**Quando o Catálogo não responde, a solicitação é recusada** com `503` e a mensagem "O catálogo está
indisponível no momento. Tente novamente em instantes." Nenhuma reserva é criada.

Aceitar em estado provisório foi avaliado e recusado. Exigiria um estado novo na reserva, uma SAGA
para confirmar ou rejeitar depois e um aviso posterior ao solicitante. O ganho é pequeno: o
solicitante está diante da tela e pode tentar de novo em segundos, e uma reserva provisória que
depois é rejeitada causa mais transtorno do que uma recusa imediata.

**A chamada é protegida em três camadas**, com Resilience4j:

| Camada | Configuração |
| --- | --- |
| *Timeout* | 1 s para conectar, 2 s para responder |
| *Retry* | até 3 tentativas, com 200 ms entre elas, só para falha de rede, *timeout* ou resposta `5xx`. Respostas `4xx` não são repetidas |
| *Circuit breaker* | abre quando 50% das últimas 10 chamadas falham, com no mínimo 5 chamadas. Aberto, recusa na hora, sem chamar o Catálogo, por 10 s; depois deixa passar 3 chamadas de teste |

O *retry* fica dentro do *circuit breaker*: uma solicitação que esgota as tentativas conta como uma
falha só.

Foram usados os módulos centrais da Resilience4j, configurados no código, sem o *starter* para
Spring Boot, cuja compatibilidade com o Spring Boot 4 ainda não está publicada.

## Consequências

- Com o Catálogo fora, a Reserva continua respondendo à consulta da agenda, ao cancelamento e às
  demais operações. Só a nova solicitação é recusada, com uma mensagem clara.
- Com o circuito aberto, a recusa é imediata, sem esperar o *timeout*, e o Catálogo deixa de receber
  chamadas enquanto se recupera.
- Uma solicitação pode demorar até cerca de 6,5 s no pior caso (três *timeouts* de 2 s mais as
  esperas), antes de o circuito abrir.
- Os valores são iniciais e devem ser revistos com medições de uso real.

## Referências

- Michael Nygard, *Release It!*, 2. ed. (2018), cap. 5 — *Timeouts* e *Circuit Breaker*.
- <https://resilience4j.readme.io/docs/circuitbreaker>
