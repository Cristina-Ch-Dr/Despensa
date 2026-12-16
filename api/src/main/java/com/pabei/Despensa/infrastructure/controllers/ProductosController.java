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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Productos de una lista de un grupo: solo los miembros del grupo pueden verlos y gestionarlos.
 * Marcar y desmarcar como comprado son PUT y DELETE sobre {@code /comprado}, así que repetirlos no
 * cambia nada.
 */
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

    @PutMapping("/{productoId}")
    public ProductoResponse editarProducto(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID del grupo debe ser un número positivo.") Long grupoId,
            @PathVariable @Positive(message = "El ID de la lista debe ser un número positivo.") Long listaId,
            @PathVariable @Positive(message = "El ID del producto debe ser un número positivo.") Long productoId,
            @Valid @RequestBody ProductoRequest request
    ) {
        return productosPort.editarProducto(grupoId, listaId, productoId, usuarioId, request);
    }

    @PutMapping("/{productoId}/comprado")
    public ProductoResponse marcarComprado(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID del grupo debe ser un número positivo.") Long grupoId,
            @PathVariable @Positive(message = "El ID de la lista debe ser un número positivo.") Long listaId,
            @PathVariable @Positive(message = "El ID del producto debe ser un número positivo.") Long productoId
    ) {
        return productosPort.marcarComprado(grupoId, listaId, productoId, usuarioId);
    }

    @DeleteMapping("/{productoId}/comprado")
    public ProductoResponse desmarcarComprado(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID del grupo debe ser un número positivo.") Long grupoId,
            @PathVariable @Positive(message = "El ID de la lista debe ser un número positivo.") Long listaId,
            @PathVariable @Positive(message = "El ID del producto debe ser un número positivo.") Long productoId
    ) {
        return productosPort.desmarcarComprado(grupoId, listaId, productoId, usuarioId);
    }

    @DeleteMapping("/{productoId}")
    public ResponseEntity<Void> quitarProducto(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID del grupo debe ser un número positivo.") Long grupoId,
            @PathVariable @Positive(message = "El ID de la lista debe ser un número positivo.") Long listaId,
            @PathVariable @Positive(message = "El ID del producto debe ser un número positivo.") Long productoId
    ) {
        productosPort.quitarProducto(grupoId, listaId, productoId, usuarioId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/comprados")
    public ResponseEntity<Void> vaciarComprados(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID del grupo debe ser un número positivo.") Long grupoId,
            @PathVariable @Positive(message = "El ID de la lista debe ser un número positivo.") Long listaId
    ) {
        productosPort.vaciarComprados(grupoId, listaId, usuarioId);
        return ResponseEntity.noContent().build();
    }
}
