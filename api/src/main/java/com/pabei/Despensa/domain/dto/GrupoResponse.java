package com.pabei.Despensa.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class GrupoResponse {
    private Long grupoId;
    private String nombre;
    private String descripcion;
    private LocalDateTime fechaCreacion;
    private List<UsuarioResponse> miembros;
    private int numeroListas;
}
