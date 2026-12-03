package com.pabei.Despensa.domain.exceptions;

/**
 * El usuario autenticado intenta actuar sobre una solicitud de amistad que no le corresponde
 * (responder una que no ha recibido o cancelar una que no ha enviado).
 */
public class SolicitudAmistadNoAutorizadaException extends RuntimeException {
    public SolicitudAmistadNoAutorizadaException(String mensaje) {
        super(mensaje);
    }
}
