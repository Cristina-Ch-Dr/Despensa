package com.pabei.Despensa.domain.dto;

import com.pabei.Despensa.domain.model.UnidadMedida;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Cuerpo para añadir (POST) o editar (PUT) un producto de una lista. Solo el nombre es obligatorio.
 * La unidad solo se guarda si hay cantidad; con cantidad y sin unidad se entiende que son unidades.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductoRequest {
    @NotBlank(message = "El nombre del producto es obligatorio.")
    @Size(max = 100, message = "El nombre del producto no puede superar los 100 caracteres.")
    private String nombre;

    @Positive(message = "La cantidad debe ser mayor que cero.")
    @DecimalMax(value = "9999", message = "La cantidad no puede ser mayor que 9999.")
    @Digits(integer = 4, fraction = 3, message = "La cantidad admite como mucho 3 decimales.")
    private BigDecimal cantidad;

    private UnidadMedida unidad;

    @Size(max = 255, message = "La nota no puede superar los 255 caracteres.")
    private String nota;
}
