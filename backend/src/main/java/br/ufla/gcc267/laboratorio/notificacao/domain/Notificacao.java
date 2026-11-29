package br.ufla.gcc267.laboratorio.notificacao.domain;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/** Agregado da Notificacao: um aviso enviado a um destinatario sobre uma reserva. */
public class Notificacao {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final UUID id;
    private final Destinatario destinatario;
    private final TipoNotificacao tipo;
    private final String mensagem;
    private final UUID reservaId;
    private final Instant enviadaEm;

    private Notificacao(UUID id, Destinatario destinatario, TipoNotificacao tipo, String mensagem, UUID reservaId,
            Instant enviadaEm) {
        this.id = id;
        this.destinatario = destinatario;
        this.tipo = tipo;
        this.mensagem = mensagem;
        this.reservaId = reservaId;
        this.enviadaEm = enviadaEm;
    }

    /** Monta o aviso sobre uma reserva no modelo da SPEC 0003. */
    public static Notificacao sobreReserva(TipoNotificacao tipo, Destinatario destinatario, UUID reservaId,
            LocalDateTime inicio, LocalDateTime fim, Instant agora) {
        if (tipo == null || destinatario == null || reservaId == null || inicio == null || fim == null) {
            throw new DadosInvalidosException("Tipo, destinatário, reserva, início e fim são obrigatórios.");
        }
        String mensagem = "Sua reserva de %s, das %s às %s, foi %s. Reserva: %s.".formatted(
                inicio.format(DATA), inicio.format(HORA), fim.format(HORA), tipo.getDesfecho(), reservaId);
        return new Notificacao(UUID.randomUUID(), destinatario, tipo, mensagem, reservaId, agora);
    }

    /** Recria uma notificacao ja gravada. Uso exclusivo do repositorio. */
    public static Notificacao reconstituir(UUID id, Destinatario destinatario, TipoNotificacao tipo, String mensagem,
            UUID reservaId, Instant enviadaEm) {
        return new Notificacao(id, destinatario, tipo, mensagem, reservaId, enviadaEm);
    }

    public UUID getId() {
        return id;
    }

    public Destinatario getDestinatario() {
        return destinatario;
    }

    public TipoNotificacao getTipo() {
        return tipo;
    }

    public String getMensagem() {
        return mensagem;
    }

    public UUID getReservaId() {
        return reservaId;
    }

    public Instant getEnviadaEm() {
        return enviadaEm;
    }
}
