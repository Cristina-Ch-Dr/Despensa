package com.pabei.Despensa.domain.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Producto común que se sugiere al escribir aunque el grupo nunca lo haya apuntado.
 *
 * <p>Guarda también el nombre normalizado (sin tildes ni mayúsculas) para poder buscar en la base de
 * datos igual en PostgreSQL que en H2, y para que no haya dos entradas que solo se diferencien en eso.
 * El nombre normalizado se calcula siempre a partir del nombre, así que no tiene setter.
 */
@Entity
@Table(name = "producto_catalogo", indexes = @Index(name = "idx_producto_catalogo_normalizado", columnList = "nombre_normalizado"))
@Getter
@NoArgsConstructor
public class ProductoCatalogo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long productoCatalogoId;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(name = "nombre_normalizado", nullable = false, unique = true, length = 100)
    private String nombreNormalizado;

    /** Solo para ordenar el catálogo; de momento no se usa al sugerir. */
    @Column(nullable = false, length = 50)
    private String categoria;

    public ProductoCatalogo(String nombre, String categoria) {
        this.nombre = nombre.trim();
        this.nombreNormalizado = TextoBusqueda.normalizar(nombre);
        this.categoria = categoria.trim();
    }
}
