package br.ufla.gcc267.laboratorio;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(ContainersDeTeste.class)
class BackendApplicationTests {

    @Test
    void contextLoads() {
    }
}
