# ADR 0010 — Rodar o sistema também em um cluster Kubernetes local, com kind

- **Status:** Proposta
- **Data:** 2026-11-29
- **Decisores:** Gabriel Fagundes

## Contexto

O sistema sobe pelo Docker Compose: quatro serviços, um PostgreSQL para cada, RabbitMQ, o API
Gateway e o front-end ([ADR 0006](0006-servicos-independentes-com-gateway.md)). A equipe quer rodar
o mesmo sistema em um cluster Kubernetes, para aprender a orquestração de containers, sem depender
de um provedor de nuvem.

Duas partes do que existe dependem do Docker:

- os dois nginx (gateway e front-end) usam o DNS interno do Docker (`127.0.0.11`) e os nomes curtos
  dos serviços;
- o teste de ponta a ponta lê log, acessa o banco e derruba o Catálogo com `docker compose`.

As credenciais ficam no `.env`, que não é versionado e é lido pelo Compose e pelos serviços rodando
fora do Docker.

## Decisão

Adotar um cluster local com **kind** (Kubernetes em containers Docker), descrito por manifestos YAML
em `k8s/` e aplicado com **Kustomize** (`kubectl apply -k`). O Docker Compose continua sendo a forma
padrão de subir o sistema; o cluster é uma segunda forma, e as duas sobem as mesmas imagens.

| Compose | Kubernetes |
| --- | --- |
| serviço Spring Boot, gateway, front-end | `Deployment` + `Service` |
| PostgreSQL e RabbitMQ, com volume | `StatefulSet` + `PersistentVolumeClaim` + `Service` |
| `healthcheck` | `startupProbe`, `readinessProbe` e `livenessProbe` |
| `depends_on` | `initContainer` que espera o banco e o RabbitMQ aceitarem conexão |
| portas 3000, 8080 e 15672 na máquina | `Service` `NodePort` mapeado pelo kind para as mesmas portas |

Tudo fica no namespace `laboratorio`.

**Credenciais.** O `Secret` do cluster é gerado a partir do `.env` pelo script de subida. O `.env`
continua sendo a única fonte das credenciais, para o Compose, para o cluster e para os serviços fora
do Docker. Sealed Secrets foi avaliado e recusado: a chave que decifra os segredos é gerada por
cluster, e cada integrante tem o próprio cluster kind, recriado com frequência. SOPS com age também
foi avaliado; não foi adotado porque as credenciais protegidas são senhas de bancos locais.

**Gateway.** Continua um nginx, agora com imagem própria (`gateway/Dockerfile`) em vez de configuração
montada por volume, para que o cluster receba a configuração dentro da imagem. A configuração dos dois
nginx vira um *template* processado na subida do container: o *resolver* vem do `/etc/resolv.conf` do
container, e o sufixo de DNS dos serviços vem da variável `SUFIXO_DNS`, vazia no Compose e
`.laboratorio.svc.cluster.local` no cluster. O sufixo é necessário porque o *resolver* do nginx não
usa os domínios de busca do `/etc/resolv.conf`.

**Teste de ponta a ponta.** O mesmo script roda contra os dois ambientes, escolhidos pela variável
`AMBIENTE` (`compose` ou `k8s`). A CI roda o teste nos dois.

LocalStack foi considerado para emular a AWS e não foi adotado: o sistema não usa nenhum serviço da
AWS.

## Consequências

- O sistema sobe em um cluster com `scripts/cluster-subir.sh`, sem conta em provedor de nuvem.
- Há duas descrições do sistema, `docker-compose.yml` e `k8s/`. Um serviço ou uma variável nova
  precisa entrar nas duas.
- O cluster soma ao consumo de memória o plano de controle do kind. Compose e cluster usam as mesmas
  portas na máquina e não sobem ao mesmo tempo.
- As imagens são construídas localmente e carregadas no nó do kind (`kind load docker-image`); não há
  registro de imagens.
- A CI ganha um job, que constrói as imagens e sobe o cluster, e fica mais longa.

## Referências

- kind — <https://kind.sigs.k8s.io/>
- Kustomize — <https://kubectl.docs.kubernetes.io/references/kustomize/>
