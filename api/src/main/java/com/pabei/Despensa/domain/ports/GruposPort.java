package com.pabei.Despensa.domain.ports;

import com.pabei.Despensa.domain.dto.GrupoResponse;

import java.util.List;

public interface GruposPort {
    List<GrupoResponse> listarGrupos(Long usuarioId);

    GrupoResponse crearGrupo(Long creadorId, String nombre, String descripcion);
}
