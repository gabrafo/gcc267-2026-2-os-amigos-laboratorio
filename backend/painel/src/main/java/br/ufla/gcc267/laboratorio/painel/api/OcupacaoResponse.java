package br.ufla.gcc267.laboratorio.painel.api;

import java.time.LocalDateTime;
import java.util.UUID;

import br.ufla.gcc267.laboratorio.painel.domain.OcupacaoDoRecurso;

/** Formato da SPEC 0005. proximaReserva e null quando nao ha reserva futura. */
public record OcupacaoResponse(
        UUID recursoId,
        String nome,
        String tipo,
        String localizacao,
        String estado,
        int reservasFuturas,
        Periodo proximaReserva,
        double horasReservadasNos7Dias) {

    public record Periodo(LocalDateTime inicio, LocalDateTime fim) {
    }

    public static OcupacaoResponse de(OcupacaoDoRecurso ocupacao) {
        return new OcupacaoResponse(
                ocupacao.recursoId(),
                ocupacao.nome(),
                ocupacao.tipo(),
                ocupacao.localizacao(),
                ocupacao.estado(),
                ocupacao.reservasFuturas(),
                ocupacao.proximaReserva().map(r -> new Periodo(r.inicio(), r.fim())).orElse(null),
                ocupacao.horasReservadasNos7Dias());
    }
}
