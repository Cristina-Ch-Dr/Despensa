package com.pabei.Despensa.domain.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InvitarAmigosRequest {
    @NotEmpty(message = "Elige al menos un amigo para invitar al grupo.")
    @Size(max = 50, message = "No puedes invitar a más de 50 amigos a la vez.")
    private List<@NotNull(message = "El ID del amigo es obligatorio.") Long> amigosIds;
}
