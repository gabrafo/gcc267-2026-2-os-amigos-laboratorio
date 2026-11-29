package br.ufla.gcc267.laboratorio.notificacao.domain;

/** O que aconteceu com a reserva, e o verbo usado na mensagem (SPEC 0003). */
public enum TipoNotificacao {
    RESERVA_CONFIRMADA("confirmada"),
    RESERVA_CANCELADA("cancelada");

    private final String desfecho;

    TipoNotificacao(String desfecho) {
        this.desfecho = desfecho;
    }

    public String getDesfecho() {
        return desfecho;
    }
}
