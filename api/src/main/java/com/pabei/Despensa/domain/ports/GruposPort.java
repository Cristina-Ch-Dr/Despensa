package com.pabei.Despensa.domain.ports;

import com.pabei.Despensa.domain.dto.GrupoResponse;

import java.util.List;

/**
 * Grupos del usuario. Todos los miembros tienen el mismo poder: cualquiera puede editar el grupo
 * y cada uno decide cuándo salir.
 */
public interface GruposPort {
    List<GrupoResponse> listarGrupos(Long usuarioId);

    /** Un grupo concreto; solo lo pueden ver sus miembros. */
    GrupoResponse obtenerGrupo(Long grupoId, Long usuarioId);

    GrupoResponse crearGrupo(Long creadorId, String nombre, String descripcion);

    GrupoResponse editarGrupo(Long grupoId, Long usuarioId, String nombre, String descripcion);

    /**
     * Saca al usuario del grupo. Si era el último miembro, el grupo se borra junto con sus listas,
     * sus productos y sus invitaciones, porque ya nadie podría verlo.
     */
    void salirDelGrupo(Long grupoId, Long usuarioId);
}
