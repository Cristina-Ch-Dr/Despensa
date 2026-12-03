package com.pabei.Despensa.domain.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Datos de alta de un usuario. Las reglas coinciden con las que ya valida el formulario de registro
 * de Angular, para que la API no dependa de que el cliente las haya comprobado.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RegistroRequest {
    @NotBlank(message = "El nombre es obligatorio.")
    @Size(min = 2, max = 50, message = "El nombre debe tener entre 2 y 50 caracteres.")
    private String nombre;

    @NotBlank(message = "Los apellidos son obligatorios.")
    @Size(min = 2, max = 100, message = "Los apellidos deben tener entre 2 y 100 caracteres.")
    private String apellidos;

    @NotBlank(message = "El email es obligatorio.")
    @Email(message = "El email debe tener un formato válido.")
    @Size(max = 254, message = "El email no puede superar los 254 caracteres.")
    private String email;

    /** BCrypt solo tiene en cuenta los primeros 72 bytes, de ahí el máximo. */
    @NotBlank(message = "La contraseña es obligatoria.")
    @Size(min = 6, max = 72, message = "La contraseña debe tener entre 6 y 72 caracteres.")
    @Pattern(
            regexp = "^(?=.*\\p{L})(?=.*\\d).*$",
            message = "La contraseña debe contener al menos una letra y un número."
    )
    private String password;
}
