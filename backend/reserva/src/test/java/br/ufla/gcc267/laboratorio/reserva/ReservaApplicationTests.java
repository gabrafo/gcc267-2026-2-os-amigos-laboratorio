package br.ufla.gcc267.laboratorio.reserva;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import({ContainersDeTeste.class, CatalogoSimuladoDeTeste.class})
class ReservaApplicationTests {

    @Test
    void contextLoads() {
    }
}
