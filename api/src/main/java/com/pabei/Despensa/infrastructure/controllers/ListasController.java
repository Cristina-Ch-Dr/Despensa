package com.pabei.Despensa.infrastructure.controllers;

import com.pabei.Despensa.domain.dto.ListaRequest;
import com.pabei.Despensa.domain.dto.ListaResponse;
import com.pabei.Despensa.domain.ports.ListasPort;
import com.pabei.Despensa.infrastructure.security.UsuarioActual;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Listas de un grupo: solo sus miembros pueden verlas y gestionarlas. */
@RestController
@RequestMapping("/api/grupos/{grupoId}/listas")
@RequiredArgsConstructor
public class ListasController {

    private final ListasPort listasPort;

    @GetMapping
    public List<ListaResponse> listarListas(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID del grupo debe ser un número positivo.") Long grupoId
    ) {
        return listasPort.listarListas(grupoId, usuarioId);
    }

    @GetMapping("/{listaId}")
    public ListaResponse verLista(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID del grupo debe ser un número positivo.") Long grupoId,
            @PathVariable @Positive(message = "El ID de la lista debe ser un número positivo.") Long listaId
    ) {
        return listasPort.verLista(grupoId, listaId, usuarioId);
    }

    @PostMapping
    public ResponseEntity<ListaResponse> crearLista(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID del grupo debe ser un número positivo.") Long grupoId,
            @Valid @RequestBody ListaRequest request
    ) {
        ListaResponse response = listasPort.crearLista(grupoId, usuarioId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{listaId}")
    public ListaResponse editarLista(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID del grupo debe ser un número positivo.") Long grupoId,
            @PathVariable @Positive(message = "El ID de la lista debe ser un número positivo.") Long listaId,
            @Valid @RequestBody ListaRequest request
    ) {
        return listasPort.editarLista(grupoId, listaId, usuarioId, request);
    }

    @DeleteMapping("/{listaId}")
    public ResponseEntity<Void> borrarLista(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID del grupo debe ser un número positivo.") Long grupoId,
            @PathVariable @Positive(message = "El ID de la lista debe ser un número positivo.") Long listaId
    ) {
        listasPort.borrarLista(grupoId, listaId, usuarioId);
        return ResponseEntity.noContent().build();
    }

    /** Ancla la lista en el inicio de quien la pide. Repetirlo no cambia nada. */
    @PutMapping("/{listaId}/anclaje")
    public ResponseEntity<Void> anclarLista(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID del grupo debe ser un número positivo.") Long grupoId,
            @PathVariable @Positive(message = "El ID de la lista debe ser un número positivo.") Long listaId
    ) {
        listasPort.anclarLista(grupoId, listaId, usuarioId);
        return ResponseEntity.noContent().build();
    }

    /** Quita la lista del inicio de quien la pide. Repetirlo no cambia nada. */
    @DeleteMapping("/{listaId}/anclaje")
    public ResponseEntity<Void> desanclarLista(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID del grupo debe ser un número positivo.") Long grupoId,
            @PathVariable @Positive(message = "El ID de la lista debe ser un número positivo.") Long listaId
    ) {
        listasPort.desanclarLista(grupoId, listaId, usuarioId);
        return ResponseEntity.noContent().build();
    }
}
