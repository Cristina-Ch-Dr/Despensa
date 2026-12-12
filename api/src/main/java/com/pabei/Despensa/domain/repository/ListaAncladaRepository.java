package com.pabei.Despensa.domain.repository;

import com.pabei.Despensa.domain.model.ListaAnclada;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ListaAncladaRepository extends JpaRepository<ListaAnclada, Long> {

    Optional<ListaAnclada> findByUsuarioUsuarioIdAndListaListaId(Long usuarioId, Long listaId);

    /** Qué lista ancló el usuario y cuándo, sin cargar las entidades. */
    interface Anclaje {
        Long getListaId();

        LocalDateTime getFechaAnclado();
    }

    @Query("""
            select a.lista.listaId as listaId, a.fechaAnclado as fechaAnclado
            from ListaAnclada a
            where a.usuario.usuarioId = :usuarioId
            """)
    List<Anclaje> anclajesDelUsuario(@Param("usuarioId") Long usuarioId);

    /** De esas listas, cuáles tiene ancladas el usuario. */
    @Query("""
            select a.lista.listaId from ListaAnclada a
            where a.usuario.usuarioId = :usuarioId and a.lista.listaId in :listasIds
            """)
    List<Long> listasAncladas(@Param("usuarioId") Long usuarioId, @Param("listasIds") Collection<Long> listasIds);

    /** Al borrar una lista desaparece de los inicios de todos los que la tenían anclada. */
    @Modifying(flushAutomatically = true)
    @Query("delete from ListaAnclada a where a.lista.listaId = :listaId")
    void borrarAnclajesDeLista(@Param("listaId") Long listaId);

    /** Al borrar un grupo, los anclajes de todas sus listas, sean de quien sean. */
    @Modifying(flushAutomatically = true)
    @Query("delete from ListaAnclada a where a.lista.listaId in (select l.listaId from Lista l where l.grupo.grupoId = :grupoId)")
    void borrarAnclajesDeGrupo(@Param("grupoId") Long grupoId);

    /** Al salir de un grupo, solo los anclajes de ese usuario en las listas del grupo. */
    @Modifying(flushAutomatically = true)
    @Query("""
            delete from ListaAnclada a
            where a.usuario.usuarioId = :usuarioId
              and a.lista.listaId in (select l.listaId from Lista l where l.grupo.grupoId = :grupoId)
            """)
    void borrarAnclajesDelUsuarioEnGrupo(@Param("usuarioId") Long usuarioId, @Param("grupoId") Long grupoId);
}
