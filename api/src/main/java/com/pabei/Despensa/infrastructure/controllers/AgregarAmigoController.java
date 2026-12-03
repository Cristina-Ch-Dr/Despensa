package com.pabei.Despensa.infrastructure.controllers;

import com.pabei.Despensa.domain.dto.EnviarSolicitudAmistadRequest;
import com.pabei.Despensa.domain.dto.SolicitudAmistadResponse;
import com.pabei.Despensa.domain.ports.AgregarAmigoPort;
import com.pabei.Despensa.infrastructure.security.UsuarioActual;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/amigos/solicitudes")
@RequiredArgsConstructor
public class AgregarAmigoController {

    private final AgregarAmigoPort agregarAmigoPort;

    @PostMapping
    public ResponseEntity<SolicitudAmistadResponse> enviarSolicitud(
            @UsuarioActual Long usuarioId,
            @Valid @RequestBody EnviarSolicitudAmistadRequest request
    ) {
        SolicitudAmistadResponse response = agregarAmigoPort.enviarSolicitud(
                usuarioId,
                request.getEmailDestinatario()
        );
        return ResponseEntity.status(201).body(response);
    }

    @PostMapping("/{solicitudId}/aceptar")
    public ResponseEntity<SolicitudAmistadResponse> aceptarSolicitud(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID de la solicitud debe ser un número positivo.") Long solicitudId
    ) {
        return ResponseEntity.ok(agregarAmigoPort.aceptarSolicitud(solicitudId, usuarioId));
    }

    @PostMapping("/{solicitudId}/rechazar")
    public ResponseEntity<SolicitudAmistadResponse> rechazarSolicitud(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID de la solicitud debe ser un número positivo.") Long solicitudId
    ) {
        return ResponseEntity.ok(agregarAmigoPort.rechazarSolicitud(solicitudId, usuarioId));
    }

    @DeleteMapping("/{solicitudId}")
    public ResponseEntity<Void> cancelarSolicitud(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID de la solicitud debe ser un número positivo.") Long solicitudId
    ) {
        agregarAmigoPort.cancelarSolicitud(solicitudId, usuarioId);
        return ResponseEntity.noContent().build();
    }
}
