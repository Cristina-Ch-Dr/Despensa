package com.pabei.Despensa.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Respuesta de login y registro: el JWT que el cliente debe enviar en
 * {@code Authorization: Bearer <token>}, cuándo caduca y los datos del usuario.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {
    private String token;
    private Instant expiraEn;
    private UsuarioResponse usuario;
}
