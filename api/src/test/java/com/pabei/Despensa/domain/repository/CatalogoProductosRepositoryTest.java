package com.pabei.Despensa.domain.repository;

import com.pabei.Despensa.domain.model.ProductoCatalogo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** La búsqueda del catálogo en la base de datos (H2 en modo PostgreSQL). */
@DataJpaTest
class CatalogoProductosRepositoryTest {

    @Autowired
    private CatalogoProductosRepository catalogoRepository;

    @BeforeEach
    void rellenar() {
        catalogoRepository.saveAll(List.of(
                new ProductoCatalogo("Sal", "Despensa"),
                new ProductoCatalogo("Salmón", "Pescado"),
                new ProductoCatalogo("Pimienta y sal", "Despensa"),
                new ProductoCatalogo("Ensalada", "Verduras"),
                new ProductoCatalogo("Leche 100% natural", "Lácteos")));
    }

    @Test
    void encuentraPorElPrincipioDelNombreODeUnaPalabraPeroNoPorEnmedio() {
        assertThat(catalogoRepository.buscarNombres("sal"))
                .containsExactlyInAnyOrder("Sal", "Salmón", "Pimienta y sal");
        assertThat(catalogoRepository.buscarNombres("salmon")).containsExactly("Salmón");
    }

    @Test
    void losComodinesEscapadosSeBuscanTalCual() {
        assertThat(catalogoRepository.buscarNombres("100\\%")).containsExactly("Leche 100% natural");
        assertThat(catalogoRepository.buscarNombres("s\\_l")).isEmpty();
    }

    @Test
    void devuelveLosNombresNormalizados() {
        assertThat(catalogoRepository.nombresNormalizados()).contains("salmon", "pimienta y sal");
    }
}
