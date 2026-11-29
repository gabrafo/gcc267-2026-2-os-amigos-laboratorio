package br.ufla.gcc267.laboratorio.painel.api;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.ufla.gcc267.laboratorio.painel.application.PainelService;

@RestController
@RequestMapping("/api/painel")
public class PainelController {

    private final PainelService painel;

    public PainelController(PainelService painel) {
        this.painel = painel;
    }

    @GetMapping("/ocupacao")
    public List<OcupacaoResponse> ocupacao() {
        return painel.ocupacao().stream().map(OcupacaoResponse::de).toList();
    }
}
