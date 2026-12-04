package com.pabei.Despensa.domain.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(
        name = "usuario",
        uniqueConstraints = @UniqueConstraint(name = "uk_usuario_email", columnNames = "email")
)
@Data
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Usuario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long usuarioId;

    private String nombre;
    private String apellidos;
    /**
     * Identifica al usuario: es único en toda la aplicación y se guarda siempre normalizado
     * (sin espacios y en minúsculas) para que "Ana@Example.com" y "ana@example.com" sean la misma cuenta.
     */
    @Column(nullable = false)
    private String email;
    private String password;

    @CreationTimestamp
    private LocalDateTime fechaCreacion;

    @ManyToMany
    @JoinTable(
            name = "usuario_amigo",
            joinColumns = @JoinColumn(name = "usuario_id"),
            inverseJoinColumns = @JoinColumn(name = "amigo_id")
    )
    private Set<Usuario> amigos = new HashSet<>();

    @ManyToMany
    @JoinTable(
            name = "usuario_grupo",
            joinColumns = @JoinColumn(name = "usuario_id"),
            inverseJoinColumns = @JoinColumn(name = "grupo_id")
    )
    private Set<Grupo> grupos = new HashSet<>();

    public void setEmail(String email) {
        this.email = normalizarEmail(email);
    }

    /**
     * Forma canónica de un email: la que se guarda y la que se debe usar al buscar usuarios por email.
     */
    public static String normalizarEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
