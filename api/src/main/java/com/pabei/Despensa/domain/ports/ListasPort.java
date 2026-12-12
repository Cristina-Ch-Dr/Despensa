package com.pabei.Despensa.domain.ports;

import com.pabei.Despensa.domain.dto.ListaRequest;
import com.pabei.Despensa.domain.dto.ListaResponse;

import java.util.List;

/**
 * Listas de un grupo. Como en los grupos, todos los miembros tienen el mismo poder: cualquiera
 * puede crear, editar y borrar listas, y quien no es miembro no puede ni verlas. Lo único personal es
 * el anclaje: cada miembro decide qué listas tiene a mano en su inicio.
 */
public interface ListasPort {
    /** Primero los próximos eventos, por fecha; después el resto, de la más reciente a la más antigua. */
    List<ListaResponse> listarListas(Long grupoId, Long usuarioId);

    /** Una lista del grupo con el recuento de sus productos. */
    ListaResponse verLista(Long grupoId, Long listaId, Long usuarioId);

    ListaResponse crearLista(Long grupoId, Long usuarioId, ListaRequest request);

    ListaResponse editarLista(Long grupoId, Long listaId, Long usuarioId, ListaRequest request);

    /** Borra la lista junto con todos sus productos y los anclajes que tuviera. */
    void borrarLista(Long grupoId, Long listaId, Long usuarioId);

    /** Ancla la lista en el inicio del usuario. Si ya estaba anclada no hace nada. */
    void anclarLista(Long grupoId, Long listaId, Long usuarioId);

    /** Quita la lista del inicio del usuario. Si no estaba anclada no hace nada. */
    void desanclarLista(Long grupoId, Long listaId, Long usuarioId);
}
