package br.ufla.gcc267.laboratorio.notificacao;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(ContainersDeTeste.class)
class NotificacaoApplicationTests {

    @Test
    void contextLoads() {
    }
}
