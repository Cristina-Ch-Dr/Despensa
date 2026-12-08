package com.pabei.Despensa.domain.repository;

import com.pabei.Despensa.domain.model.Lista;
import org.springframework.data.jpa.repository.JpaRepository;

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
}
