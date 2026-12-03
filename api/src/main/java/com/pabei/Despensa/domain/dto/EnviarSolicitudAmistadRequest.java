package com.pabei.Despensa.domain.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class EnviarSolicitudAmistadRequest {
    @NotBlank(message = "El email del destinatario es obligatorio.")
    @Email(message = "El email del destinatario debe tener un formato válido.")
    private String emailDestinatario;
}
