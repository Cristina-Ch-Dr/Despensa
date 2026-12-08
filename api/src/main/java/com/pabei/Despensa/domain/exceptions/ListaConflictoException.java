package com.pabei.Despensa.domain.exceptions;

/** Ya hay otra lista con el mismo nombre en el grupo. */
public class ListaConflictoException extends RuntimeException {
    public ListaConflictoException(String mensaje) {
        super(mensaje);
    }
}
