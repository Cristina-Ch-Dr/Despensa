package com.pabei.Despensa.infrastructure.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Configuración de los tokens JWT ({@code despensa.jwt.*}).
 *
 * @param secret     clave HMAC con la que se firman y validan los tokens (HS256). Debe tener al menos
 *                   32 caracteres y no se versiona: se lee de {@code DESPENSA_JWT_SECRET} o del
 *                   {@code application.properties} local.
 * @param expiration duración de la sesión. Por defecto 30 días para no tener que iniciar sesión a menudo.
 * @param issuer     emisor que se escribe en el claim {@code iss} y se exige al validar.
 */
@Validated
@ConfigurationProperties(prefix = "despensa.jwt")
public record JwtProperties(
        @NotBlank(message = "Falta despensa.jwt.secret (variable de entorno DESPENSA_JWT_SECRET).")
        @Size(min = 32, message = "despensa.jwt.secret debe tener al menos 32 caracteres para HS256.")
        String secret,

        @NotNull
        @DefaultValue("30d")
        Duration expiration,

        @NotBlank
        @DefaultValue("despensa")
        String issuer
) {
}
