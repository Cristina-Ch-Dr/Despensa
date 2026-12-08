package com.pabei.Despensa.infrastructure.controllers;

import com.pabei.Despensa.domain.dto.CrearGrupoRequest;
import com.pabei.Despensa.domain.dto.EditarGrupoRequest;
import com.pabei.Despensa.domain.dto.GrupoResponse;
import com.pabei.Despensa.domain.ports.GruposPort;
import com.pabei.Despensa.infrastructure.security.UsuarioActual;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/grupos")
@RequiredArgsConstructor
public class GruposController {

    private final GruposPort gruposPort;

    @GetMapping
    public List<GrupoResponse> listarGrupos(@UsuarioActual Long usuarioId) {
        return gruposPort.listarGrupos(usuarioId);
    }

    @GetMapping("/{grupoId}")
    public GrupoResponse obtenerGrupo(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID del grupo debe ser un número positivo.") Long grupoId
    ) {
        return gruposPort.obtenerGrupo(grupoId, usuarioId);
    }

    @PostMapping
    public ResponseEntity<GrupoResponse> crearGrupo(
            @UsuarioActual Long usuarioId,
            @Valid @RequestBody CrearGrupoRequest request
    ) {
        GrupoResponse response = gruposPort.crearGrupo(usuarioId, request.getNombre(), request.getDescripcion());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{grupoId}")
    public GrupoResponse editarGrupo(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID del grupo debe ser un número positivo.") Long grupoId,
            @Valid @RequestBody EditarGrupoRequest request
    ) {
        return gruposPort.editarGrupo(grupoId, usuarioId, request.getNombre(), request.getDescripcion());
    }

    @PostMapping("/{grupoId}/salir")
    public ResponseEntity<Void> salirDelGrupo(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID del grupo debe ser un número positivo.") Long grupoId
    ) {
        gruposPort.salirDelGrupo(grupoId, usuarioId);
        return ResponseEntity.noContent().build();
    }
}
