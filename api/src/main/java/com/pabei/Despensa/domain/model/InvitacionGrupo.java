package com.pabei.Despensa.domain.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Invitación de un miembro a uno de sus amigos para unirse a un grupo.
 * El amigo solo pasa a ser miembro cuando la acepta.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
public class InvitacionGrupo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long invitacionId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "grupo_id", nullable = false)
    private Grupo grupo;

    @ManyToOne(optional = false)
    @JoinColumn(name = "invitante_id", nullable = false)
    private Usuario invitante;

    @ManyToOne(optional = false)
    @JoinColumn(name = "invitado_id", nullable = false)
    private Usuario invitado;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoInvitacionGrupo estado = EstadoInvitacionGrupo.PENDIENTE;

    @CreationTimestamp
    private LocalDateTime fechaCreacion;
}
