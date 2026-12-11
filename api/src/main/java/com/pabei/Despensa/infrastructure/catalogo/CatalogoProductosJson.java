package com.pabei.Despensa.infrastructure.catalogo;

import com.pabei.Despensa.domain.model.ProductoCatalogo;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lee el catálogo semilla de {@code catalogo-productos.json}: un objeto con una lista de nombres por
 * categoría, pensado para que sea fácil de ampliar. Se vuelca a la base de datos al arrancar.
 */
@Component
public class CatalogoProductosJson {

    static final String FICHERO = "catalogo-productos.json";

    private static final TypeReference<LinkedHashMap<String, List<String>>> FORMATO = new TypeReference<>() {
    };

    private final Resource fichero;

    public CatalogoProductosJson() {
        this(new ClassPathResource(FICHERO));
    }

    CatalogoProductosJson(Resource fichero) {
        this.fichero = fichero;
    }

    /** Los productos en el orden del fichero, sin nombres vacíos. Puede haber repetidos: los quita quien los guarda. */
    public List<ProductoCatalogo> leer() {
        try (InputStream contenido = fichero.getInputStream()) {
            Map<String, List<String>> porCategoria = JsonMapper.builder().build().readValue(contenido, FORMATO);
            return porCategoria.entrySet().stream()
                    .flatMap(categoria -> categoria.getValue().stream()
                            .filter(nombre -> nombre != null && !nombre.isBlank())
                            .map(nombre -> new ProductoCatalogo(nombre, categoria.getKey())))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("No se ha podido leer el catálogo de productos " + fichero.getDescription(), e);
        }
    }
}
