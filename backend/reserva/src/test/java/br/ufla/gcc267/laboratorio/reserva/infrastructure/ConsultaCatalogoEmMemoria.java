package br.ufla.gcc267.laboratorio.reserva.infrastructure;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import br.ufla.gcc267.laboratorio.reserva.application.CatalogoIndisponivelException;
import br.ufla.gcc267.laboratorio.reserva.application.ConsultaCatalogo;
import br.ufla.gcc267.laboratorio.reserva.domain.Perfil;

/** Catalogo simulado, para os testes da Reserva nao dependerem do servico de Catalogo. */
public class ConsultaCatalogoEmMemoria implements ConsultaCatalogo {

    private final Map<UUID, Set<Perfil>> perfisAceitos = new ConcurrentHashMap<>();
    private volatile boolean foraDoAr;

    /** Cadastra um recurso disponivel, reservavel pelos perfis informados, ou por todos se nenhum. */
    public UUID recurso(Perfil... perfis) {
        UUID id = UUID.randomUUID();
        perfisAceitos.put(id, perfis.length == 0 ? EnumSet.allOf(Perfil.class) : EnumSet.copyOf(List.of(perfis)));
        return id;
    }

    /** Cadastra um recurso que nao pode ser reservado por ninguem, como um recurso em manutencao. */
    public UUID recursoIndisponivel() {
        UUID id = UUID.randomUUID();
        perfisAceitos.put(id, EnumSet.noneOf(Perfil.class));
        return id;
    }

    /** Simula o Catalogo fora do ar (true) ou de volta (false). */
    public void foraDoAr(boolean fora) {
        this.foraDoAr = fora;
    }

    @Override
    public Situacao consultar(UUID recursoId, Perfil perfil) {
        if (foraDoAr) {
            throw new CatalogoIndisponivelException(new IllegalStateException("Catálogo simulado fora do ar."));
        }
        Set<Perfil> aceitos = perfisAceitos.get(recursoId);
        if (aceitos == null) {
            return Situacao.INEXISTENTE;
        }
        return aceitos.contains(perfil) ? Situacao.RESERVAVEL : Situacao.NAO_RESERVAVEL;
    }
}
