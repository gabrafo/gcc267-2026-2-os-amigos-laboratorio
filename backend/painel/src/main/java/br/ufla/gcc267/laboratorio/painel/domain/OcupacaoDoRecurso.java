package br.ufla.gcc267.laboratorio.painel.domain;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Uma linha da consulta de ocupacao (SPEC 0005): os dados do recurso e as contas sobre as reservas
 * confirmadas dele, a partir de "agora" no fuso do campus.
 */
public record OcupacaoDoRecurso(
        UUID recursoId,
        String nome,
        String tipo,
        String localizacao,
        String estado,
        int reservasFuturas,
        Optional<ReservaNoPainel> proximaReserva,
        double horasReservadasNos7Dias) {

    private static final Duration JANELA = Duration.ofDays(7);
    private static final double MINUTOS_POR_HORA = 60.0;

    public static OcupacaoDoRecurso calcular(RecursoNoPainel recurso, List<ReservaNoPainel> reservas,
            LocalDateTime agora) {
        List<ReservaNoPainel> futuras = reservas.stream()
                .filter(r -> r.confirmada() && r.recursoId().equals(recurso.recursoId()) && r.fim().isAfter(agora))
                .sorted(Comparator.comparing(ReservaNoPainel::inicio))
                .toList();
        LocalDateTime limite = agora.plus(JANELA);
        long minutosNos7Dias = futuras.stream()
                .filter(r -> !r.inicio().isBefore(agora) && r.inicio().isBefore(limite))
                .mapToLong(r -> r.duracao().toMinutes())
                .sum();
        return new OcupacaoDoRecurso(
                recurso.recursoId(),
                recurso.nome(),
                recurso.tipo(),
                recurso.localizacao(),
                recurso.estado(),
                futuras.size(),
                futuras.stream().findFirst(),
                minutosNos7Dias / MINUTOS_POR_HORA);
    }
}
