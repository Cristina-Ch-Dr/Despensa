package com.pabei.Despensa.domain.ports;

import com.pabei.Despensa.domain.dto.ProductoRequest;
import com.pabei.Despensa.domain.dto.ProductoResponse;

import java.util.List;

/**
 * Productos de una lista de un grupo. Como con las listas, cualquier miembro del grupo puede verlos,
 * añadirlos, marcarlos como comprados, editarlos y quitarlos. La lista solo se encuentra desde la URL
 * de su propio grupo y el producto solo desde la de su propia lista.
 */
public interface ProductosPort {
    /** Primero lo pendiente, por orden de llegada, y después lo comprado, de lo último comprado a lo primero. */
    List<ProductoResponse> listarProductos(Long grupoId, Long listaId, Long usuarioId);

    /** No deja apuntar dos veces algo que aún está por comprar en la misma lista. */
    ProductoResponse anadirProducto(Long grupoId, Long listaId, Long usuarioId, ProductoRequest request);

    /**
     * Cambia nombre, cantidad, unidad y nota. Si el producto sigue pendiente, no deja ponerle el nombre
     * de otro que también está por comprar.
     */
    ProductoResponse editarProducto(Long grupoId, Long listaId, Long productoId, Long usuarioId, ProductoRequest request);

    /** Guarda quién lo compró y cuándo. Si ya estaba comprado, no cambia nada. */
    ProductoResponse marcarComprado(Long grupoId, Long listaId, Long productoId, Long usuarioId);

    /**
     * Lo devuelve a lo pendiente y olvida quién lo compró. Falla si mientras tanto se ha vuelto a
     * apuntar otro con el mismo nombre. Si no estaba comprado, no cambia nada.
     */
    ProductoResponse desmarcarComprado(Long grupoId, Long listaId, Long productoId, Long usuarioId);

    void quitarProducto(Long grupoId, Long listaId, Long productoId, Long usuarioId);

    /** Quita de una vez todo lo ya comprado de la lista. */
    void vaciarComprados(Long grupoId, Long listaId, Long usuarioId);
}
