package br.ufla.gcc267.laboratorio.notificacao.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.ufla.gcc267.laboratorio.notificacao.domain.Destinatario;
import br.ufla.gcc267.laboratorio.notificacao.domain.Notificacao;
import br.ufla.gcc267.laboratorio.notificacao.domain.NotificacaoRepository;
import br.ufla.gcc267.laboratorio.notificacao.domain.TipoNotificacao;

/** Casos de uso da Notificacao (SPEC 0003). Cada metodo roda em uma transacao. */
@Service
@Transactional
public class NotificacaoService {

    private static final Logger LOG = LoggerFactory.getLogger(NotificacaoService.class);

    private final NotificacaoRepository repositorio;
    private final MensagensProcessadas processadas;
    private final CanalDeEnvio canal;
    private final Clock relogio;

    public NotificacaoService(NotificacaoRepository repositorio, MensagensProcessadas processadas,
            CanalDeEnvio canal, Clock relogio) {
        this.repositorio = repositorio;
        this.processadas = processadas;
        this.canal = canal;
        this.relogio = relogio;
    }

    /**
     * Passos 4 e 5 da SPEC 0003, na mesma transacao. Se o envio ou a gravacao falhar, o registro da
     * mensagem tambem e desfeito, e ela pode ser processada de novo.
     */
    public void notificarSobreReserva(UUID mensagemId, TipoNotificacao tipo, String destinatario, UUID reservaId,
            LocalDateTime inicio, LocalDateTime fim) {
        if (!processadas.registrarSeNova(mensagemId)) {
            LOG.info("Mensagem {} já processada; ignorada.", mensagemId);
            return;
        }
        Notificacao notificacao = Notificacao.sobreReserva(
                tipo, new Destinatario(destinatario), reservaId, inicio, fim, relogio.instant());
        canal.enviar(notificacao);
        repositorio.salvar(notificacao);
    }

    public List<Notificacao> historico(String destinatario) {
        return repositorio.listarPorDestinatario(new Destinatario(destinatario));
    }
}
