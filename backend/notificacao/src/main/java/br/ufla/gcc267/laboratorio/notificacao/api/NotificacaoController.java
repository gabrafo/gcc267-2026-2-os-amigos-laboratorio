package br.ufla.gcc267.laboratorio.notificacao.api;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.ufla.gcc267.laboratorio.notificacao.application.NotificacaoService;

@RestController
@RequestMapping("/api/notificacoes")
public class NotificacaoController {

    private final NotificacaoService notificacoes;

    public NotificacaoController(NotificacaoService notificacoes) {
        this.notificacoes = notificacoes;
    }

    @GetMapping
    public List<NotificacaoResponse> historico(@RequestParam String destinatario) {
        return notificacoes.historico(destinatario).stream().map(NotificacaoResponse::de).toList();
    }
}
