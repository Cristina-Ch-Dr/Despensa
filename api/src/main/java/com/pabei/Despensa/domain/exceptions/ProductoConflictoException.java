package com.pabei.Despensa.domain.exceptions;

/** El producto ya está apuntado en la lista y todavía no se ha comprado. */
public class ProductoConflictoException extends RuntimeException {
    public ProductoConflictoException(String mensaje) {
        super(mensaje);
    }
}
