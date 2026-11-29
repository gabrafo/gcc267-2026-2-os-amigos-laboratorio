package br.ufla.gcc267.laboratorio.notificacao.infrastructure;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import br.ufla.gcc267.laboratorio.notificacao.domain.Destinatario;
import br.ufla.gcc267.laboratorio.notificacao.domain.Notificacao;
import br.ufla.gcc267.laboratorio.notificacao.domain.NotificacaoRepository;

/** Repositorio em memoria para os testes que nao precisam de banco. */
public class NotificacaoRepositoryEmMemoria implements NotificacaoRepository {

    private final List<Notificacao> notificacoes = new CopyOnWriteArrayList<>();

    @Override
    public void salvar(Notificacao notificacao) {
        notificacoes.add(notificacao);
    }

    @Override
    public List<Notificacao> listarPorDestinatario(Destinatario destinatario) {
        return notificacoes.stream()
                .filter(n -> n.getDestinatario().equals(destinatario))
                .sorted(Comparator.comparing(Notificacao::getEnviadaEm).reversed())
                .toList();
    }
}
