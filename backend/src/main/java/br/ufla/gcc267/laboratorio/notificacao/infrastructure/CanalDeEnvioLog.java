package br.ufla.gcc267.laboratorio.notificacao.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import br.ufla.gcc267.laboratorio.notificacao.application.CanalDeEnvio;
import br.ufla.gcc267.laboratorio.notificacao.domain.Notificacao;

/** Canal simulado: registra a mensagem no log. Um canal de e-mail substitui este adaptador (SPEC 0003). */
@Component
public class CanalDeEnvioLog implements CanalDeEnvio {

    private static final Logger LOG = LoggerFactory.getLogger(CanalDeEnvioLog.class);

    @Override
    public void enviar(Notificacao notificacao) {
        LOG.info("Notificação para {}: {}", notificacao.getDestinatario().endereco(), notificacao.getMensagem());
    }
}
