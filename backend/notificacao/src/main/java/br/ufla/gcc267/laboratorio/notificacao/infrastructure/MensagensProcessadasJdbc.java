package br.ufla.gcc267.laboratorio.notificacao.infrastructure;

import java.util.UUID;

import org.springframework.stereotype.Repository;

import br.ufla.gcc267.laboratorio.chassi.mensageria.RegistroDeMensagensProcessadas;
import br.ufla.gcc267.laboratorio.notificacao.application.MensagensProcessadas;

/** Usa o registro do chassi, na tabela notificacao.mensagem_processada (ADR 0005). */
@Repository
public class MensagensProcessadasJdbc implements MensagensProcessadas {

    private final RegistroDeMensagensProcessadas registro;

    public MensagensProcessadasJdbc(RegistroDeMensagensProcessadas registro) {
        this.registro = registro;
    }

    @Override
    public boolean registrarSeNova(UUID mensagemId) {
        return registro.registrarSeNova(mensagemId);
    }
}
