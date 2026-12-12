package com.pabei.Despensa.domain.dto;

import com.pabei.Despensa.domain.model.UnidadMedida;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/** Lo justo de un producto pendiente para enseñarlo en la vista previa de una lista del inicio. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductoVistaPreviaResponse {
    private Long productoId;
    private String nombre;
    private BigDecimal cantidad;
    private UnidadMedida unidad;
}
