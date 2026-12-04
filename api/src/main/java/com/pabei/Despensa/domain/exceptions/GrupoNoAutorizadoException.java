package com.pabei.Despensa.domain.exceptions;

/**
 * El usuario autenticado intenta actuar sobre un grupo o una invitación que no le corresponde
 * (invitar a un grupo del que no es miembro o responder una invitación que no ha recibido).
 */
public class GrupoNoAutorizadoException extends RuntimeException {
    public GrupoNoAutorizadoException(String mensaje) {
        super(mensaje);
    }
}
