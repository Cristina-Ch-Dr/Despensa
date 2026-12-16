package com.pabei.Despensa.domain.exceptions;

/** El producto no existe o no pertenece a la lista indicada en la URL. */
public class ProductoNoEncontradoException extends RuntimeException {
    public ProductoNoEncontradoException(Long productoId) {
        super("No se encontró el producto con ID " + productoId);
    }
}
