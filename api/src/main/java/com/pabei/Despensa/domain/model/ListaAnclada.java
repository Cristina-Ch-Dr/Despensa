package com.pabei.Despensa.domain.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Lista que un usuario ha anclado para tenerla siempre a mano en el inicio.
 *
 * <p>El anclaje es personal: que Ana ancle la compra semanal de "Casa" no cambia lo que ven el resto
 * de miembros del grupo. Una lista solo se puede anclar una vez por usuario.
 */
@Entity
@Table(
        name = "lista_anclada",
        uniqueConstraints = @UniqueConstraint(name = "uk_lista_anclada_usuario_lista", columnNames = {"usuario_id", "lista_id"})
)
@Getter
@Setter
@NoArgsConstructor
public class ListaAnclada {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long listaAncladaId;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "lista_id", nullable = false)
    private Lista lista;

    /** Las ancladas se muestran de la última anclada a la primera. */
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime fechaAnclado;

    public ListaAnclada(Usuario usuario, Lista lista) {
        this.usuario = usuario;
        this.lista = lista;
    }
}
