package com.pabei.Despensa.domain.repository;

import com.pabei.Despensa.domain.model.Lista;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ListaRepository extends JpaRepository<Lista, Long> {
    List<Lista> findByNombre(String nombre);
    List<Lista> findByGrupoGrupoId(Long grupoId);
    Optional<Lista> findByNombreAndGrupoGrupoId(String nombre, Long grupoId);

    /** La lista solo se encuentra si pertenece al grupo: así no se puede tocar una lista desde la URL de otro grupo. */
    Optional<Lista> findByListaIdAndGrupoGrupoId(Long listaId, Long grupoId);

    boolean existsByGrupoGrupoIdAndNombreIgnoreCase(Long grupoId, String nombre);

    /** Como el anterior, pero sin contar la propia lista: sirve para renombrarla. */
    boolean existsByGrupoGrupoIdAndNombreIgnoreCaseAndListaIdNot(Long grupoId, String nombre, Long listaId);

    /** Todas las listas de los grupos de los que el usuario es miembro, con su grupo ya cargado. */
    @Query("""
            select l from Lista l
            join fetch l.grupo g
            where exists (select 1 from g.usuarios u where u.usuarioId = :usuarioId)
            """)
    List<Lista> findListasDelUsuario(@Param("usuarioId") Long usuarioId);
}
