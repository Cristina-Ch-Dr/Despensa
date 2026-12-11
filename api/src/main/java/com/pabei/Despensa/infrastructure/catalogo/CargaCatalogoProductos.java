package com.pabei.Despensa.infrastructure.catalogo;

import com.pabei.Despensa.domain.model.ProductoCatalogo;
import com.pabei.Despensa.domain.repository.CatalogoProductosRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Al arrancar, añade a la tabla {@code producto_catalogo} los productos del JSON que aún no estén.
 *
 * <p>Solo añade, nunca borra ni modifica: así, ampliar el JSON basta para que los productos nuevos
 * lleguen a cualquier base de datos, y lo que ya hay en la tabla se respeta. Se compara por el nombre
 * normalizado, así que "Platanos" no se añade si ya existe "Plátanos".
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CargaCatalogoProductos implements ApplicationRunner {

    private final CatalogoProductosJson catalogoJson;
    private final CatalogoProductosRepository catalogoRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Set<String> existentes = new HashSet<>(catalogoRepository.nombresNormalizados());
        List<ProductoCatalogo> nuevos = new ArrayList<>();
        for (ProductoCatalogo producto : catalogoJson.leer()) {
            // add devuelve false si ya estaba en la tabla o repetido dentro del propio JSON.
            if (existentes.add(producto.getNombreNormalizado())) {
                nuevos.add(producto);
            }
        }
        if (!nuevos.isEmpty()) {
            catalogoRepository.saveAll(nuevos);
            log.info("Catálogo de productos: {} productos añadidos", nuevos.size());
        }
    }
}
