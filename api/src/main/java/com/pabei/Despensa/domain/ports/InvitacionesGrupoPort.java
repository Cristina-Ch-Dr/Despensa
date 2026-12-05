package com.pabei.Despensa.domain.ports;

import com.pabei.Despensa.domain.dto.InvitacionGrupoResponse;

import java.util.List;

/**
 * Invitaciones para unirse a un grupo. Cualquier miembro puede invitar a sus amigos
 * (todos los miembros tienen el mismo poder) y el invitado decide si acepta o rechaza.
 */
public interface InvitacionesGrupoPort {
    List<InvitacionGrupoResponse> invitarAmigos(Long grupoId, Long invitanteId, List<Long> amigosIds);

    /** Invitaciones pendientes de un grupo; solo las pueden ver sus miembros. */
    List<InvitacionGrupoResponse> listarPendientesDelGrupo(Long grupoId, Long usuarioId);

    /** Invitaciones pendientes que ha recibido el usuario, las más recientes primero. */
    List<InvitacionGrupoResponse> listarPendientesRecibidas(Long usuarioId);

    InvitacionGrupoResponse aceptarInvitacion(Long invitacionId, Long invitadoId);

    InvitacionGrupoResponse rechazarInvitacion(Long invitacionId, Long invitadoId);

    /**
     * Retira una invitación pendiente. La puede cancelar cualquier miembro del grupo, no solo
     * quien la envió, igual que cualquiera puede invitar.
     */
    void cancelarInvitacion(Long invitacionId, Long usuarioId);
}
