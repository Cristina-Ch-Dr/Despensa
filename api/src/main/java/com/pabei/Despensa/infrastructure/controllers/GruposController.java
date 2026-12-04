package com.pabei.Despensa.infrastructure.controllers;

import com.pabei.Despensa.domain.dto.CrearGrupoRequest;
import com.pabei.Despensa.domain.dto.GrupoResponse;
import com.pabei.Despensa.domain.ports.GruposPort;
import com.pabei.Despensa.infrastructure.security.UsuarioActual;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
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

    @PostMapping
    public ResponseEntity<GrupoResponse> crearGrupo(
            @UsuarioActual Long usuarioId,
            @Valid @RequestBody CrearGrupoRequest request
    ) {
        GrupoResponse response = gruposPort.crearGrupo(usuarioId, request.getNombre(), request.getDescripcion());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
