package com.pabei.Despensa.domain.exceptions;

/** La lista no existe o no pertenece al grupo indicado en la URL. */
public class ListaNoEncontradaException extends RuntimeException {
    public ListaNoEncontradaException(Long listaId) {
        super("No se encontró la lista con ID " + listaId);
    }
}
