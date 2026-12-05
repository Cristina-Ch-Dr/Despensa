package com.pabei.Despensa.infrastructure.controllers;

import com.pabei.Despensa.domain.dto.InvitacionGrupoResponse;
import com.pabei.Despensa.domain.dto.InvitarAmigosRequest;
import com.pabei.Despensa.domain.ports.InvitacionesGrupoPort;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/grupos")
@RequiredArgsConstructor
public class InvitacionesGrupoController {

    private final InvitacionesGrupoPort invitacionesGrupoPort;

    @PostMapping("/{grupoId}/invitaciones")
    public ResponseEntity<List<InvitacionGrupoResponse>> invitarAmigos(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID del grupo debe ser un número positivo.") Long grupoId,
            @Valid @RequestBody InvitarAmigosRequest request
    ) {
        List<InvitacionGrupoResponse> response =
                invitacionesGrupoPort.invitarAmigos(grupoId, usuarioId, request.getAmigosIds());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{grupoId}/invitaciones")
    public List<InvitacionGrupoResponse> listarPendientesDelGrupo(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID del grupo debe ser un número positivo.") Long grupoId
    ) {
        return invitacionesGrupoPort.listarPendientesDelGrupo(grupoId, usuarioId);
    }

    @GetMapping("/invitaciones")
    public List<InvitacionGrupoResponse> listarPendientesRecibidas(@UsuarioActual Long usuarioId) {
        return invitacionesGrupoPort.listarPendientesRecibidas(usuarioId);
    }

    @PostMapping("/invitaciones/{invitacionId}/aceptar")
    public InvitacionGrupoResponse aceptarInvitacion(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID de la invitación debe ser un número positivo.") Long invitacionId
    ) {
        return invitacionesGrupoPort.aceptarInvitacion(invitacionId, usuarioId);
    }

    @PostMapping("/invitaciones/{invitacionId}/rechazar")
    public InvitacionGrupoResponse rechazarInvitacion(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID de la invitación debe ser un número positivo.") Long invitacionId
    ) {
        return invitacionesGrupoPort.rechazarInvitacion(invitacionId, usuarioId);
    }

    @DeleteMapping("/invitaciones/{invitacionId}")
    public ResponseEntity<Void> cancelarInvitacion(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID de la invitación debe ser un número positivo.") Long invitacionId
    ) {
        invitacionesGrupoPort.cancelarInvitacion(invitacionId, usuarioId);
        return ResponseEntity.noContent().build();
    }
}
