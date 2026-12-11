package com.pabei.Despensa.domain.dto;

import com.pabei.Despensa.domain.model.OrigenSugerencia;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Nombre de producto que se propone mientras se escribe, y de dónde sale. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SugerenciaProductoResponse {
    private String nombre;
    private OrigenSugerencia origen;
}
