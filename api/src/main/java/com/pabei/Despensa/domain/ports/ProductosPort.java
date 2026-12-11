package com.pabei.Despensa.domain.ports;

import com.pabei.Despensa.domain.dto.ProductoRequest;
import com.pabei.Despensa.domain.dto.ProductoResponse;

import java.util.List;

/**
 * Productos de una lista de un grupo. Como con las listas, cualquier miembro del grupo puede verlos
 * y añadirlos, y la lista solo se encuentra desde la URL de su propio grupo.
 */
public interface ProductosPort {
    /** Primero lo pendiente de comprar y después lo comprado; dentro de cada bloque, por orden de llegada. */
    List<ProductoResponse> listarProductos(Long grupoId, Long listaId, Long usuarioId);

    /** No deja apuntar dos veces algo que aún está por comprar en la misma lista. */
    ProductoResponse anadirProducto(Long grupoId, Long listaId, Long usuarioId, ProductoRequest request);
}
