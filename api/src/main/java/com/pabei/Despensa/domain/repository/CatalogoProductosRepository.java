package com.pabei.Despensa.domain.repository;

import com.pabei.Despensa.domain.model.ProductoCatalogo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Set;

/** Catálogo de productos comunes que se sugieren cuando el grupo aún no tiene historial que encaje. */
public interface CatalogoProductosRepository extends JpaRepository<ProductoCatalogo, Long> {

    /**
     * Nombres cuyo principio, o el de alguna de sus palabras, coincide con el texto. El texto tiene que
     * llegar ya normalizado y con los comodines de LIKE escapados con '\'.
     */
    @Query("""
            select p.nombre from ProductoCatalogo p
            where p.nombreNormalizado like concat(:texto, '%') escape '\\'
               or p.nombreNormalizado like concat('% ', :texto, '%') escape '\\'
            """)
    List<String> buscarNombres(@Param("texto") String texto);

    @Query("select p.nombreNormalizado from ProductoCatalogo p")
    Set<String> nombresNormalizados();
}
