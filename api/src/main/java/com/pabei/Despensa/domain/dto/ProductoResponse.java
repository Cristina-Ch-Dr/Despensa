package com.pabei.Despensa.domain.dto;

import com.pabei.Despensa.domain.model.UnidadMedida;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Producto de una lista, con quién lo añadió y, si ya se compró, quién y cuándo. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductoResponse {
    private Long productoId;
    private Long listaId;
    private String nombre;
    private BigDecimal cantidad;
    private UnidadMedida unidad;
    private String nota;
    private boolean comprado;
    private UsuarioResponse creadoPor;
    private UsuarioResponse compradoPor;
    private LocalDateTime fechaCreacion;
    private LocalDateTime fechaCompra;
}
