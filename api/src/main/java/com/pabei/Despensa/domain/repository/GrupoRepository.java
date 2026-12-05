package com.pabei.Despensa.domain.repository;

import com.pabei.Despensa.domain.model.Grupo;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface GrupoRepository extends JpaRepository<Grupo, Long> {
    List<Grupo> findByNombre(String nombre);
    Optional<Grupo> findByNombreAndUsuariosUsuarioId(String nombre, Long usuarioId);

    boolean existsByNombreIgnoreCaseAndUsuariosUsuarioId(String nombre, Long usuarioId);

    /** Como el anterior, pero sin contar el propio grupo: sirve para renombrarlo. */
    boolean existsByNombreIgnoreCaseAndUsuariosUsuarioIdAndGrupoIdNot(String nombre, Long usuarioId, Long grupoId);

    /**
     * Grupos de los que el usuario es miembro, los más recientes primero.
     * Trae miembros y listas en la misma consulta para no lanzar una por grupo al mapear la respuesta.
     */
    @EntityGraph(attributePaths = {"usuarios", "listas"})
    @Query("""
            select g from Grupo g
            where exists (select 1 from g.usuarios u where u.usuarioId = :usuarioId)
            order by g.fechaCreacion desc, g.grupoId desc
            """)
    List<Grupo> findGruposDelUsuario(@Param("usuarioId") Long usuarioId);
}
