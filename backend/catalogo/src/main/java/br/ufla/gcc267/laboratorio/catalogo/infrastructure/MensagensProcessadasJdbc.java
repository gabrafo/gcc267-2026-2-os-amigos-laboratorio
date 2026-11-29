package br.ufla.gcc267.laboratorio.catalogo.infrastructure;

import java.util.UUID;

import org.springframework.stereotype.Repository;

import br.ufla.gcc267.laboratorio.catalogo.application.MensagensProcessadas;
import br.ufla.gcc267.laboratorio.chassi.mensageria.RegistroDeMensagensProcessadas;

/** Usa o registro do chassi, na tabela catalogo.mensagem_processada (ADR 0005). */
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
