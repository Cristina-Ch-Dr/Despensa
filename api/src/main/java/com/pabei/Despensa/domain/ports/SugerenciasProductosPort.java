package com.pabei.Despensa.domain.ports;

import com.pabei.Despensa.domain.dto.SugerenciaProductoResponse;

import java.util.List;

/**
 * Sugerencias de nombres de producto mientras se apunta algo en una lista. Como el resto de lo que hay
 * dentro de un grupo, solo sus miembros pueden pedirlas.
 */
public interface SugerenciasProductosPort {
    /** Texto mínimo (sin contar espacios) para empezar a sugerir. */
    int MIN_CARACTERES = 2;

    /** Como mucho, cuántas sugerencias se devuelven. */
    int MAX_SUGERENCIAS = 8;

    /**
     * Primero lo que el grupo ya ha apuntado alguna vez (lo más usado antes) y después el catálogo de
     * productos comunes. No distingue mayúsculas ni tildes, y no propone lo que ya está por comprar en
     * la lista, porque no se podría volver a apuntar.
     */
    List<SugerenciaProductoResponse> sugerirProductos(Long grupoId, Long listaId, Long usuarioId, String texto);
}
