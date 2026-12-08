package com.pabei.Despensa.domain.dto;

import com.pabei.Despensa.domain.model.TipoLista;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * Cuerpo para crear (POST) o editar (PUT) una lista de un grupo.
 * Sin tipo se entiende que es una lista de la compra; la fecha solo se guarda en los eventos.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ListaRequest {
    @NotBlank(message = "El nombre de la lista es obligatorio.")
    @Size(max = 50, message = "El nombre de la lista no puede superar los 50 caracteres.")
    private String nombre;

    @Size(max = 255, message = "La descripción no puede superar los 255 caracteres.")
    private String descripcion;

    private TipoLista tipo;

    private LocalDate fechaEvento;
}
