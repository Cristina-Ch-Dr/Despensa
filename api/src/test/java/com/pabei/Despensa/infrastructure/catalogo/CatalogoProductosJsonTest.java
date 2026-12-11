package com.pabei.Despensa.infrastructure.catalogo;

import com.pabei.Despensa.domain.model.ProductoCatalogo;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogoProductosJsonTest {

    @Test
    void elCatalogoRealTieneUnosDoscientosProductosSinRepetir() {
        List<ProductoCatalogo> productos = new CatalogoProductosJson().leer();

        assertTrue(productos.size() >= 200, "El catálogo debería tener unos 200 productos y tiene " + productos.size());
        assertEquals(productos.size(), productos.stream().map(ProductoCatalogo::getNombreNormalizado).distinct().count(),
                "No debería haber dos productos que solo se diferencien en tildes o mayúsculas");
        assertTrue(productos.stream().anyMatch(producto -> producto.getNombre().equals("Plátanos")),
                "Las tildes se leen bien en UTF-8");
        assertTrue(productos.stream().allMatch(producto -> producto.getNombre().length() <= 100
                        && producto.getCategoria().length() <= 50),
                "Todo tiene que caber en las columnas de la tabla");
    }

    @Test
    void leeCadaProductoConSuCategoriaYSinNombresVacios() {
        List<ProductoCatalogo> productos = new CatalogoProductosJson(json("""
                {"Frutas": [" Plátanos ", "Peras"], "Otros": ["", "Sal"]}
                """)).leer();

        assertEquals(List.of("Plátanos", "Peras", "Sal"), productos.stream().map(ProductoCatalogo::getNombre).toList());
        assertEquals(List.of("platanos", "peras", "sal"),
                productos.stream().map(ProductoCatalogo::getNombreNormalizado).toList());
        assertEquals(List.of("Frutas", "Frutas", "Otros"), productos.stream().map(ProductoCatalogo::getCategoria).toList());
    }

    @Test
    void siElFicheroNoExisteFallaConUnMensajeClaro() {
        CatalogoProductosJson catalogo = new CatalogoProductosJson(new ClassPathResource("no-existe.json"));

        RuntimeException error = assertThrows(RuntimeException.class, catalogo::leer);
        assertTrue(error.getMessage().contains("catálogo"));
    }

    private static ByteArrayResource json(String contenido) {
        return new ByteArrayResource(contenido.getBytes(StandardCharsets.UTF_8));
    }
}
