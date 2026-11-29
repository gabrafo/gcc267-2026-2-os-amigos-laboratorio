#!/usr/bin/env bash
# Sobe o sistema em um cluster Kubernetes local, com kind (ADR 0010). Pode ser rodado de novo: cria
# o cluster so se ele nao existir, reconstroi as imagens e reinicia os servicos com elas.
#
#   1. cria o cluster "laboratorio" (k8s/kind.yaml)
#   2. constroi as imagens dos quatro servicos, do gateway e do front-end e as carrega no no do kind
#   3. gera o Secret "credenciais" a partir do .env
#   4. aplica os manifestos (kubectl apply -k k8s) e espera tudo ficar pronto
#
# Uso: scripts/cluster-subir.sh   (precisa de docker, kind e kubectl, e do .env na raiz)
# O Compose usa as mesmas portas na maquina: derrube-o antes (docker compose down).
set -euo pipefail
cd "$(dirname "$0")/.."

CLUSTER=laboratorio
NAMESPACE=laboratorio
TAG=local
SERVICOS=(catalogo reserva notificacao painel)
KUBECTL=(kubectl --context "kind-$CLUSTER")

[ -f .env ] || { echo "Falta o .env na raiz do repositorio: cp .env.example .env" >&2; exit 1; }

echo "== Cluster"
if kind get clusters 2>/dev/null | grep -qx "$CLUSTER"; then
    echo "cluster $CLUSTER ja existe"
else
    kind create cluster --config k8s/kind.yaml
fi

echo "== Imagens"
imagens=()
for servico in "${SERVICOS[@]}"; do
    docker build -q -t "laboratorio/$servico:$TAG" --build-arg SERVICO="$servico" backend
    imagens+=("laboratorio/$servico:$TAG")
done
docker build -q -t "laboratorio/gateway:$TAG" gateway
docker build -q -t "laboratorio/frontend:$TAG" frontend
imagens+=("laboratorio/gateway:$TAG" "laboratorio/frontend:$TAG")
# O no do kind nao enxerga as imagens do Docker da maquina: elas sao copiadas para dentro dele.
kind load docker-image --name "$CLUSTER" "${imagens[@]}"

echo "== Credenciais"
"${KUBECTL[@]}" apply -f k8s/namespace.yaml
# O .env e a unica fonte das credenciais (ADR 0010). --dry-run + apply cria ou atualiza o Secret.
"${KUBECTL[@]}" -n "$NAMESPACE" create secret generic credenciais --from-env-file=.env \
    --dry-run=client -o yaml | "${KUBECTL[@]}" apply -f -

echo "== Manifestos"
ja_existia=$("${KUBECTL[@]}" -n "$NAMESPACE" get deployments -o name)
"${KUBECTL[@]}" apply -k k8s
# A tag das imagens nao muda entre builds, entao o Kubernetes nao percebe imagem nova sozinho.
if [ -n "$ja_existia" ]; then
    "${KUBECTL[@]}" -n "$NAMESPACE" rollout restart deployment
fi

echo "== Esperando ficar pronto"
for recurso in $("${KUBECTL[@]}" -n "$NAMESPACE" get statefulsets,deployments -o name); do
    "${KUBECTL[@]}" -n "$NAMESPACE" rollout status "$recurso" --timeout=300s
done

# Pod pronto ainda nao quer dizer Service pronto: o kube-proxy leva alguns instantes para incluir o
# pod nas regras do Service. A verificacao sai do pod do gateway, pelo mesmo caminho das requisicoes.
portas=(8081 8082 8083 8084)
for i in "${!SERVICOS[@]}"; do
    url="http://${SERVICOS[$i]}:${portas[$i]}/actuator/health/readiness"
    for tentativa in $(seq 60); do
        if "${KUBECTL[@]}" -n "$NAMESPACE" exec deployment/gateway -- wget -qO- "$url" > /dev/null 2>&1
        then
            echo "Service ${SERVICOS[$i]} encaminha para o pod"
            break
        fi
        [ "$tentativa" = 60 ] && { echo "Service ${SERVICOS[$i]} nao respondeu em 60s" >&2; exit 1; }
        sleep 1
    done
done

cat <<FIM

Sistema no ar no cluster $CLUSTER (namespace $NAMESPACE):
  front-end              http://localhost:3000
  API Gateway            http://localhost:8080/api/health
  painel do RabbitMQ     http://localhost:15672
Teste de ponta a ponta:  AMBIENTE=k8s scripts/teste-ponta-a-ponta.sh
Derrubar:                scripts/cluster-derrubar.sh
FIM
