package com.pabei.Despensa.domain.ports;

import com.pabei.Despensa.domain.dto.ListaInicioResponse;

import java.util.List;

/** Lo que el usuario ve nada más entrar: sus listas más a mano, de todos sus grupos. */
public interface InicioPort {
    /** Como mucho, cuántas listas sin anclar se enseñan además de las ancladas. */
    int MAX_RECIENTES = 6;

    /** Como mucho, cuántos productos pendientes trae la vista previa de cada lista. */
    int MAX_VISTA_PREVIA = 4;

    /**
     * Primero las listas ancladas, de la última anclada a la primera; después, hasta
     * {@value #MAX_RECIENTES} listas sin anclar, de la que tiene actividad más reciente (se creó, se
     * apuntó o se compró algo) a la que menos. Solo salen listas de grupos de los que es miembro.
     */
    List<ListaInicioResponse> listasDelInicio(Long usuarioId);
}
