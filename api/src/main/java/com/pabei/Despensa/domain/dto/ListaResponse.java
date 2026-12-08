package com.pabei.Despensa.domain.dto;

import com.pabei.Despensa.domain.model.TipoLista;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Resumen de una lista de un grupo, con el recuento de sus productos (sin los productos). */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ListaResponse {
    private Long listaId;
    private Long grupoId;
    private String nombre;
    private String descripcion;
    private TipoLista tipo;
    private LocalDate fechaEvento;
    private LocalDateTime fechaCreacion;
    private long productosTotales;
    private long productosPendientes;
}
