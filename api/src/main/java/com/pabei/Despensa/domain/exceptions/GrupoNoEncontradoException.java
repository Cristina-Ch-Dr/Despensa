package com.pabei.Despensa.domain.exceptions;

public class GrupoNoEncontradoException extends RuntimeException {
    public GrupoNoEncontradoException(Long grupoId) {
        super("No se encontró el grupo con ID " + grupoId);
    }
}
