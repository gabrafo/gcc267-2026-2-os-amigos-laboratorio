package br.ufla.gcc267.laboratorio.notificacao.infrastructure;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import br.ufla.gcc267.laboratorio.notificacao.application.MensagensProcessadas;

/** Registro em memoria para os testes que nao precisam de banco. Nao desfaz nada em caso de erro. */
public class MensagensProcessadasEmMemoria implements MensagensProcessadas {

    private final Set<UUID> processadas = ConcurrentHashMap.newKeySet();

    @Override
    public boolean registrarSeNova(UUID mensagemId) {
        return processadas.add(mensagemId);
    }
}
