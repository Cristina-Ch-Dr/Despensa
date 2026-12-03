package com.pabei.Despensa.domain.model;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Producto apuntado en una lista de la compra.
 *
 * <p>Cada producto pertenece a una única lista y guarda quién lo añadió y, si ya se ha comprado,
 * quién lo compró y cuándo. El estado de compra solo se cambia con {@link #marcarComprado(Usuario)}
 * y {@link #desmarcarComprado()}, para que {@code comprado}, {@code compradoPor} y
 * {@code fechaCompra} sean siempre coherentes entre sí.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
public class Producto {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long productoId;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "lista_id", nullable = false)
    private Lista lista;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(precision = 10, scale = 3)
    private BigDecimal cantidad;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private UnidadMedida unidad;

    private String nota;

    @Setter(AccessLevel.NONE)
    @Column(nullable = false)
    private boolean comprado = false;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "creado_por_id", nullable = false)
    private Usuario creadoPor;

    @Setter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comprado_por_id")
    private Usuario compradoPor;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @Setter(AccessLevel.NONE)
    private LocalDateTime fechaCompra;

    public void marcarComprado(Usuario usuario) {
        Objects.requireNonNull(usuario, "Hay que indicar quién ha comprado el producto");
        this.comprado = true;
        this.compradoPor = usuario;
        this.fechaCompra = LocalDateTime.now();
    }

    public void desmarcarComprado() {
        this.comprado = false;
        this.compradoPor = null;
        this.fechaCompra = null;
    }
}
