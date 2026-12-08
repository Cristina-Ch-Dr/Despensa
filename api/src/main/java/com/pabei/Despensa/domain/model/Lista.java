package com.pabei.Despensa.domain.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class Lista {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long listaId;

    private String nombre;
    private String descripcion;

    /** Con valor por defecto en la BD para que ddl-auto=update pueda añadir la columna a listas ya existentes. */
    @Enumerated(EnumType.STRING)
    @ColumnDefault("'COMPRA'")
    @Column(nullable = false, length = 20)
    private TipoLista tipo = TipoLista.COMPRA;

    /** Día del evento. Solo tiene sentido en listas de tipo {@link TipoLista#EVENTO} y es opcional. */
    private LocalDate fechaEvento;

    @CreationTimestamp
    private LocalDateTime fechaCreacion;

    @ManyToOne
    @JoinColumn(name = "grupo_id", nullable = false)
    private Grupo grupo;

    /** Primero lo pendiente de comprar y, dentro de cada bloque, por orden de llegada. */
    @OneToMany(mappedBy = "lista", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("comprado ASC, fechaCreacion ASC")
    private List<Producto> productos = new ArrayList<>();

    public void agregarProducto(Producto producto) {
        productos.add(producto);
        producto.setLista(this);
    }

    public void quitarProducto(Producto producto) {
        productos.remove(producto);
        producto.setLista(null);
    }
}
