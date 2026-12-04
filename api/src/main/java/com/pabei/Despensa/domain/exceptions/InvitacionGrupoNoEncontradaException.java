package com.pabei.Despensa.domain.exceptions;

public class InvitacionGrupoNoEncontradaException extends RuntimeException {
    public InvitacionGrupoNoEncontradaException(Long invitacionId) {
        super("No se encontró la invitación al grupo con ID " + invitacionId);
    }
}
