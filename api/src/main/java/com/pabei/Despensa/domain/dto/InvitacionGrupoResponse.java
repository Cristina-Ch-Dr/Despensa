package com.pabei.Despensa.domain.dto;

import com.pabei.Despensa.domain.model.EstadoInvitacionGrupo;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InvitacionGrupoResponse {
    private Long invitacionId;
    private Long grupoId;
    private String nombreGrupo;
    private UsuarioResponse invitante;
    private UsuarioResponse invitado;
    private EstadoInvitacionGrupo estado;
    private LocalDateTime fechaCreacion;
}
