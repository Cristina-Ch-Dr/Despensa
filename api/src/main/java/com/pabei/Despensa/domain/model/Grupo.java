package com.pabei.Despensa.domain.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class Grupo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long grupoId;

    private String nombre;
    private String descripcion;

    @CreationTimestamp
    private LocalDateTime fechaCreacion;

    @ManyToMany(mappedBy = "grupos")
    private Set<Usuario> usuarios = new HashSet<>();

    @OneToMany(mappedBy = "grupo", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<Lista> listas = new HashSet<>();

    /** Usuario es el lado propietario de usuario_grupo: hay que actualizar ambos lados. */
    public void agregarMiembro(Usuario usuario) {
        usuarios.add(usuario);
        usuario.getGrupos().add(this);
    }

    /** Igual que {@link #agregarMiembro(Usuario)}: hay que quitarlo de ambos lados. */
    public void quitarMiembro(Usuario usuario) {
        usuarios.remove(usuario);
        usuario.getGrupos().remove(this);
    }

    public void agregarLista(Lista lista) {
        listas.add(lista);
        lista.setGrupo(this);
    }

    public void quitarLista(Lista lista) {
        listas.remove(lista);
        lista.setGrupo(null);
    }
}
