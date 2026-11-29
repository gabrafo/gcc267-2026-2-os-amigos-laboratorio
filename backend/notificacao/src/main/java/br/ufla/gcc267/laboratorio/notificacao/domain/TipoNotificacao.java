package br.ufla.gcc267.laboratorio.notificacao.domain;

/** O que aconteceu com a reserva, e o desfecho usado na mensagem (SPECs 0003 e 0004). */
public enum TipoNotificacao {
    RESERVA_CONFIRMADA("confirmada"),
    RESERVA_CANCELADA("cancelada"),
    RESERVA_CANCELADA_POR_MANUTENCAO("cancelada porque o recurso entrou em manutenção");

    private final String desfecho;

    TipoNotificacao(String desfecho) {
        this.desfecho = desfecho;
    }

    public String getDesfecho() {
        return desfecho;
    }
}
