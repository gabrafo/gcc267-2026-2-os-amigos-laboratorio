#!/usr/bin/env bash
# Teste de ponta a ponta contra o sistema no ar (docker compose up), sempre pelo API Gateway.
# Exercita o que os testes de cada servico nao alcancam sozinhos, porque atravessa servicos:
#
#   1. reserva confirmada vira notificacao (SPEC 0003)
#   2. o painel de ocupacao acompanha as reservas (CQRS, SPEC 0005)
#   3. SAGA de manutencao: reservas canceladas e solicitantes avisados (SPEC 0004)
#   4. o correlation-id da requisicao aparece no log de todos os servicos envolvidos (ADR 0006)
#   5. compensacao da SAGA: recurso em uso volta a Disponivel (SPEC 0004)
#   6. queda do Catalogo: 503 na solicitacao, o resto continua respondendo (ADR 0007)
#
# Uso: scripts/teste-ponta-a-ponta.sh   (precisa de curl e jq; API=... muda o endereco do gateway)
set -euo pipefail

API="${API:-http://localhost:8080/api}"
SUFIXO="$(date +%s)-$RANDOM"
ESPERA_MAX=40
RESPOSTA="$(mktemp)"
trap 'rm -f "$RESPOSTA"' EXIT

passo() { printf '\n== %s\n' "$*"; }
ok() { printf '   ok: %s\n' "$*"; }
falha() { printf '   FALHOU: %s\n' "$*" >&2; exit 1; }

# verificar "descricao" comando...: o comando precisa dar certo na hora, sem esperar.
verificar() {
    local descricao="$1"; shift
    if "$@" > /dev/null 2>&1; then ok "$descricao"; else falha "$descricao"; fi
}

# esperar "descricao" comando...: repete o comando ate ele dar certo, por ate ESPERA_MAX segundos.
esperar() {
    local descricao="$1"; shift
    for _ in $(seq "$ESPERA_MAX"); do
        if "$@" > /dev/null 2>&1; then ok "$descricao"; return 0; fi
        sleep 1
    done
    falha "$descricao (esperou ${ESPERA_MAX}s)"
}

# post caminho json [correlation-id] -> imprime "status corpo"
post() {
    local cabecalho=()
    [ -n "${3:-}" ] && cabecalho=(-H "X-Correlation-Id: $3")
    curl -s -o "$RESPOSTA" -w '%{http_code}' -X POST "$API$1" \
        -H 'Content-Type: application/json' "${cabecalho[@]}" -d "$2"
}

get() { curl -fsS "$API$1"; }

amanha="$(TZ=America/Sao_Paulo date -d tomorrow +%F)"

cadastrar() {
    local status
    status=$(post /catalogo/recursos "{\"nome\": \"$1 $SUFIXO\", \"tipo\": \"$2\", \"localizacao\": \"DCC\", \"capacidade\": $3}")
    [ "$status" = 201 ] || falha "cadastro de $1 respondeu $status: $(cat "$RESPOSTA")"
    jq -r .id "$RESPOSTA"
}

reservar() { # recurso solicitante perfil inicio fim
    post /reservas "{\"recursoId\": \"$1\", \"solicitante\": \"$2\", \"perfil\": \"$3\",
        \"inicio\": \"${amanha}T$4\", \"fim\": \"${amanha}T$5\"}"
}

notificacoes_de() { get "/notificacoes?destinatario=$1"; }
ocupacao_de() { get /painel/ocupacao | jq -e --arg id "$1" '.[] | select(.recursoId == $id)'; }
estado_do_recurso() { get "/catalogo/recursos/$1" | jq -r .estado; }

tem_notificacao() { notificacoes_de "$1" | jq -e --arg t "$2" 'any(.[]; .tipo == $t)'; }
painel_mostra() { ocupacao_de "$1" | jq -e "$2"; }
reservas_canceladas() { get "/reservas?recursoId=$1" | jq -e 'length > 0 and all(.[]; .estado == "CANCELADA")'; }
recurso_esta() { [ "$(estado_do_recurso "$1")" = "$2" ]; }

passo "Sistema no ar"
gateway_no_ar() { get /health | jq -e '.status == "UP"'; }
verificar "gateway responde" gateway_no_ar

passo "1. Reserva confirmada vira notificacao"
lab=$(cadastrar "Lab E2E" LABORATORIO 30)
joao="joao-$SUFIXO@ufla.br"
maria="maria-$SUFIXO@ufla.br"
[ "$(reservar "$lab" "$joao" DOCENTE 14:00 16:00)" = 201 ] || falha "reserva do joao: $(cat "$RESPOSTA")"
[ "$(reservar "$lab" "$maria" COORDENACAO 08:00 10:00)" = 201 ] || falha "reserva da maria: $(cat "$RESPOSTA")"
[ "$(reservar "$lab" "outro-$SUFIXO@ufla.br" DOCENTE 15:00 17:00)" = 409 ] || falha "conflito deveria dar 409"
ok "duas reservas confirmadas e o conflito recusado com 409"
esperar "joao recebeu RESERVA_CONFIRMADA" tem_notificacao "$joao" RESERVA_CONFIRMADA

passo "2. Painel de ocupacao acompanha as reservas"
esperar "painel mostra 2 reservas futuras e 4 h nos 7 dias" \
    painel_mostra "$lab" '.reservasFuturas == 2 and .horasReservadasNos7Dias == 4'

passo "3. SAGA: manutencao cancela as reservas e avisa os solicitantes"
correlacao="e2e-$SUFIXO"
[ "$(post "/catalogo/recursos/$lab/manutencao" '{}' "$correlacao")" = 200 ] || falha "envio para manutencao"
esperar "as duas reservas do laboratorio foram canceladas" reservas_canceladas "$lab"
esperar "joao recebeu RESERVA_CANCELADA_POR_MANUTENCAO" tem_notificacao "$joao" RESERVA_CANCELADA_POR_MANUTENCAO
esperar "maria recebeu RESERVA_CANCELADA_POR_MANUTENCAO" tem_notificacao "$maria" RESERVA_CANCELADA_POR_MANUTENCAO
esperar "painel mostra o laboratorio em manutencao e sem reservas" \
    painel_mostra "$lab" '.estado == "EM_MANUTENCAO" and .reservasFuturas == 0'
verificar "sem reserva em uso, o recurso continua em manutencao" recurso_esta "$lab" EM_MANUTENCAO

passo "4. O correlation-id da requisicao segue pela SAGA inteira"
log_tem_correlacao() { docker compose logs --no-color "$1" 2>/dev/null | grep -q "\[$correlacao\]"; }
for servico in catalogo reserva notificacao; do
    esperar "log do servico $servico tem [$correlacao]" log_tem_correlacao "$servico"
done

passo "5. Compensacao: recurso em uso volta a Disponivel"
# A API nao cria reserva que ja comecou (antecedencia minima), entao a reserva em uso e gravada
# direto no banco da Reserva. O periodo precisa caber no horario de funcionamento (07:00 a 22:00).
agora_minutos=$((10#$(TZ=America/Sao_Paulo date +%H) * 60 + 10#$(TZ=America/Sao_Paulo date +%M)))
if [ "$agora_minutos" -lt $((7 * 60 + 10)) ] || [ "$agora_minutos" -gt $((21 * 60 + 30)) ]; then
    echo "   pulado: fora do horario de funcionamento no campus; o caminho e coberto pelos testes de integracao"
else
    bancada=$(cadastrar "Bancada E2E" BANCADA 2)
    inicio="$(TZ=America/Sao_Paulo date -d '-10 minutes' '+%F %H:%M')"
    fim="$(TZ=America/Sao_Paulo date -d '+20 minutes' '+%F %H:%M')"
    docker compose exec -T postgres-reserva sh -c "psql -q -U \"\$POSTGRES_USER\" -d reserva -c \"
        INSERT INTO reserva.reserva (id, recurso_id, solicitante, perfil, inicio, fim, estado)
        VALUES (gen_random_uuid(), '$bancada', 'em-uso-$SUFIXO@ufla.br', 'DOCENTE', '$inicio', '$fim', 'CONFIRMADA')\"" \
        > /dev/null
    [ "$(post "/catalogo/recursos/$bancada/manutencao" '{}')" = 200 ] || falha "envio da bancada para manutencao"
    ok "bancada enviada para manutencao com uma reserva em uso"
    esperar "compensacao devolveu a bancada a DISPONIVEL" recurso_esta "$bancada" DISPONIVEL
fi

passo "6. Queda do Catalogo: o sistema degrada, nao morre"
equipamento=$(cadastrar "Osciloscopio E2E" EQUIPAMENTO 1)
docker compose stop catalogo > /dev/null 2>&1
status=$(reservar "$equipamento" "$joao" DOCENTE 18:00 19:00)
[ "$status" = 503 ] || falha "com o Catalogo fora, a solicitacao deveria dar 503, deu $status"
jq -e '.mensagem | test("indispon")' "$RESPOSTA" > /dev/null || falha "503 sem mensagem"
ok "solicitacao recusada com 503: $(jq -r .mensagem "$RESPOSTA")"
reservas_do_joao() { get "/reservas?solicitante=$joao" | jq -e 'length == 1 and .[0].estado == "CANCELADA"'; }
verificar "consulta de reservas continua respondendo" reservas_do_joao
verificar "notificacoes continuam respondendo" tem_notificacao "$joao" RESERVA_CONFIRMADA
verificar "painel continua respondendo, com os ultimos dados" painel_mostra "$lab" '.estado == "EM_MANUTENCAO"'
docker compose start catalogo > /dev/null 2>&1
reserva_volta() { [ "$(reservar "$equipamento" "$joao" DOCENTE 18:00 19:00)" = 201 ]; }
ESPERA_MAX=90 esperar "Catalogo de volta: a solicitacao e aceita de novo" reserva_volta

printf '\nTodos os passos passaram.\n'
