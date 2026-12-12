package com.pabei.Despensa.domain.dto;

import com.pabei.Despensa.domain.model.TipoLista;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

/**
 * Lista tal y como se enseña en el inicio: con su grupo, el recuento de productos, si el usuario la
 * tiene anclada y una vista previa de los primeros productos que quedan por comprar.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ListaInicioResponse {
    private Long listaId;
    private Long grupoId;
    private String nombreGrupo;
    private String nombre;
    private TipoLista tipo;
    private LocalDate fechaEvento;
    private long productosTotales;
    private long productosPendientes;
    private boolean anclada;
    /** Los primeros pendientes por orden de llegada; como mucho {@code InicioPort.MAX_VISTA_PREVIA}. */
    private List<ProductoVistaPreviaResponse> vistaPrevia;
}
