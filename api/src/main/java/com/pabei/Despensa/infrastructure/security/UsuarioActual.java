package com.pabei.Despensa.infrastructure.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Inyecta en un parámetro {@code Long} de un controlador el ID del usuario autenticado,
 * obtenido del {@code sub} del JWT. Sustituye a los IDs que antes enviaba el cliente.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface UsuarioActual {
}
