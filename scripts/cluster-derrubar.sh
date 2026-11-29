#!/usr/bin/env bash
# Apaga o cluster kind do laboratorio (ADR 0010), com os volumes: os dados dos bancos se perdem.
# Uso: scripts/cluster-derrubar.sh   (precisa de kind)
set -euo pipefail
kind delete cluster --name laboratorio
