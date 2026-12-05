package com.pabei.Despensa.domain.repository;

import com.pabei.Despensa.domain.model.EstadoInvitacionGrupo;
import com.pabei.Despensa.domain.model.InvitacionGrupo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InvitacionGrupoRepository extends JpaRepository<InvitacionGrupo, Long> {
    boolean existsByGrupo_GrupoIdAndInvitado_UsuarioIdAndEstado(
            Long grupoId,
            Long invitadoId,
            EstadoInvitacionGrupo estado
    );

    List<InvitacionGrupo> findAllByInvitado_UsuarioIdAndEstadoOrderByFechaCreacionDesc(
            Long invitadoId,
            EstadoInvitacionGrupo estado
    );

    List<InvitacionGrupo> findAllByGrupo_GrupoIdAndEstado(Long grupoId, EstadoInvitacionGrupo estado);

    /** Todas las invitaciones del grupo, respondidas o no; se usa antes de borrar el grupo. */
    void deleteAllByGrupo_GrupoId(Long grupoId);
}
