package com.pabei.Despensa.infrastructure.controllers;

import com.pabei.Despensa.domain.dto.ProductoRequest;
import com.pabei.Despensa.domain.dto.ProductoResponse;
import com.pabei.Despensa.domain.ports.ProductosPort;
import com.pabei.Despensa.infrastructure.security.UsuarioActual;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Productos de una lista de un grupo: solo los miembros del grupo pueden verlos y añadirlos. */
@RestController
@RequestMapping("/api/grupos/{grupoId}/listas/{listaId}/productos")
@RequiredArgsConstructor
public class ProductosController {

    private final ProductosPort productosPort;

    @GetMapping
    public List<ProductoResponse> listarProductos(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID del grupo debe ser un número positivo.") Long grupoId,
            @PathVariable @Positive(message = "El ID de la lista debe ser un número positivo.") Long listaId
    ) {
        return productosPort.listarProductos(grupoId, listaId, usuarioId);
    }

    @PostMapping
    public ResponseEntity<ProductoResponse> anadirProducto(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID del grupo debe ser un número positivo.") Long grupoId,
            @PathVariable @Positive(message = "El ID de la lista debe ser un número positivo.") Long listaId,
            @Valid @RequestBody ProductoRequest request
    ) {
        ProductoResponse response = productosPort.anadirProducto(grupoId, listaId, usuarioId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
