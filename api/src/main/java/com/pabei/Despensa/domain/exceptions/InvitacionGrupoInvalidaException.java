package com.pabei.Despensa.domain.exceptions;

/**
 * La invitación no tiene sentido: se invita a alguien que no es amigo del usuario que invita.
 */
public class InvitacionGrupoInvalidaException extends RuntimeException {
    public InvitacionGrupoInvalidaException(String mensaje) {
        super(mensaje);
    }
}
