package com.pabei.Despensa.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Cuerpo de PUT /api/grupos/{grupoId}: mismas reglas que al crear el grupo. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class EditarGrupoRequest {
    @NotBlank(message = "El nombre del grupo es obligatorio.")
    @Size(max = 50, message = "El nombre del grupo no puede superar los 50 caracteres.")
    private String nombre;

    @Size(max = 255, message = "La descripción no puede superar los 255 caracteres.")
    private String descripcion;
}
