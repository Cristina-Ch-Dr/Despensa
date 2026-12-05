package com.pabei.Despensa.application.services;

import com.pabei.Despensa.domain.dto.InvitacionGrupoResponse;
import com.pabei.Despensa.domain.dto.UsuarioResponse;
import com.pabei.Despensa.domain.exceptions.GrupoConflictoException;
import com.pabei.Despensa.domain.exceptions.GrupoNoAutorizadoException;
import com.pabei.Despensa.domain.exceptions.GrupoNoEncontradoException;
import com.pabei.Despensa.domain.exceptions.InvitacionGrupoInvalidaException;
import com.pabei.Despensa.domain.exceptions.InvitacionGrupoNoEncontradaException;
import com.pabei.Despensa.domain.exceptions.UsuarioNoEncontradoException;
import com.pabei.Despensa.domain.model.EstadoInvitacionGrupo;
import com.pabei.Despensa.domain.model.Grupo;
import com.pabei.Despensa.domain.model.InvitacionGrupo;
import com.pabei.Despensa.domain.model.Usuario;
import com.pabei.Despensa.domain.ports.InvitacionesGrupoPort;
import com.pabei.Despensa.domain.repository.GrupoRepository;
import com.pabei.Despensa.domain.repository.InvitacionGrupoRepository;
import com.pabei.Despensa.domain.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class InvitacionesGrupoService implements InvitacionesGrupoPort {

    private final GrupoRepository grupoRepository;
    private final UsuarioRepository usuarioRepository;
    private final InvitacionGrupoRepository invitacionGrupoRepository;

    @Override
    public List<InvitacionGrupoResponse> invitarAmigos(Long grupoId, Long invitanteId, List<Long> amigosIds) {
        Grupo grupo = buscarGrupoDelMiembro(grupoId, invitanteId);
        Usuario invitante = usuarioRepository.findById(invitanteId)
                .orElseThrow(() -> new UsuarioNoEncontradoException(invitanteId.toString()));
        Map<Long, Usuario> amigosPorId = invitante.getAmigos().stream()
                .collect(Collectors.toMap(Usuario::getUsuarioId, Function.identity()));

        // Se valida a todos antes de guardar nada: o se invita a todos o a ninguno.
        List<Usuario> invitados = new LinkedHashSet<>(amigosIds).stream()
                .map(amigoId -> {
                    Usuario amigo = amigosPorId.get(amigoId);
                    if (amigo == null) {
                        throw new InvitacionGrupoInvalidaException("Solo puedes invitar al grupo a tus amigos.");
                    }
                    return amigo;
                })
                .toList();

        List<String> yaMiembros = invitados.stream()
                .filter(amigo -> esMiembro(grupo, amigo.getUsuarioId()))
                .map(Usuario::getNombre)
                .toList();
        if (!yaMiembros.isEmpty()) {
            throw new GrupoConflictoException("Ya forman parte del grupo: " + String.join(", ", yaMiembros) + ".");
        }

        List<String> yaInvitados = invitados.stream()
                .filter(amigo -> tieneInvitacionPendiente(grupoId, amigo.getUsuarioId()))
                .map(Usuario::getNombre)
                .toList();
        if (!yaInvitados.isEmpty()) {
            throw new GrupoConflictoException(
                    "Ya tienen una invitación pendiente a este grupo: " + String.join(", ", yaInvitados) + "."
            );
        }

        List<InvitacionGrupo> nuevas = invitados.stream()
                .map(invitado -> {
                    InvitacionGrupo invitacion = new InvitacionGrupo();
                    invitacion.setGrupo(grupo);
                    invitacion.setInvitante(invitante);
                    invitacion.setInvitado(invitado);
                    return invitacion;
                })
                .toList();
        return invitacionGrupoRepository.saveAll(nuevas).stream()
                .map(this::mapearInvitacion)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvitacionGrupoResponse> listarPendientesDelGrupo(Long grupoId, Long usuarioId) {
        buscarGrupoDelMiembro(grupoId, usuarioId);
        return invitacionGrupoRepository.findAllByGrupo_GrupoIdAndEstado(grupoId, EstadoInvitacionGrupo.PENDIENTE)
                .stream()
                .map(this::mapearInvitacion)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvitacionGrupoResponse> listarPendientesRecibidas(Long usuarioId) {
        return invitacionGrupoRepository
                .findAllByInvitado_UsuarioIdAndEstadoOrderByFechaCreacionDesc(usuarioId, EstadoInvitacionGrupo.PENDIENTE)
                .stream()
                .map(this::mapearInvitacion)
                .toList();
    }

    @Override
    public InvitacionGrupoResponse aceptarInvitacion(Long invitacionId, Long invitadoId) {
        InvitacionGrupo invitacion = buscarInvitacionPendiente(invitacionId, invitadoId);
        // Usuario es el lado propietario de usuario_grupo: agregarMiembro actualiza ambos lados
        // y, al ser entidades gestionadas, el cambio se guarda al confirmar la transacción.
        invitacion.getGrupo().agregarMiembro(invitacion.getInvitado());
        invitacion.setEstado(EstadoInvitacionGrupo.ACEPTADA);
        return mapearInvitacion(invitacionGrupoRepository.save(invitacion));
    }

    @Override
    public InvitacionGrupoResponse rechazarInvitacion(Long invitacionId, Long invitadoId) {
        InvitacionGrupo invitacion = buscarInvitacionPendiente(invitacionId, invitadoId);
        invitacion.setEstado(EstadoInvitacionGrupo.RECHAZADA);
        return mapearInvitacion(invitacionGrupoRepository.save(invitacion));
    }

    @Override
    public void cancelarInvitacion(Long invitacionId, Long usuarioId) {
        InvitacionGrupo invitacion = invitacionGrupoRepository.findById(invitacionId)
                .orElseThrow(() -> new InvitacionGrupoNoEncontradaException(invitacionId));
        if (!esMiembro(invitacion.getGrupo(), usuarioId)) {
            throw new GrupoNoAutorizadoException("Solo los miembros del grupo pueden gestionar sus invitaciones.");
        }
        if (invitacion.getEstado() != EstadoInvitacionGrupo.PENDIENTE) {
            throw new GrupoConflictoException("Solo se pueden cancelar invitaciones pendientes.");
        }
        // Como las solicitudes de amistad canceladas, se borra: así se puede volver a invitar más tarde.
        invitacionGrupoRepository.delete(invitacion);
    }

    private Grupo buscarGrupoDelMiembro(Long grupoId, Long usuarioId) {
        Grupo grupo = grupoRepository.findById(grupoId)
                .orElseThrow(() -> new GrupoNoEncontradoException(grupoId));
        if (!esMiembro(grupo, usuarioId)) {
            throw new GrupoNoAutorizadoException("Solo los miembros del grupo pueden gestionar sus invitaciones.");
        }
        return grupo;
    }

    private InvitacionGrupo buscarInvitacionPendiente(Long invitacionId, Long invitadoId) {
        InvitacionGrupo invitacion = invitacionGrupoRepository.findById(invitacionId)
                .orElseThrow(() -> new InvitacionGrupoNoEncontradaException(invitacionId));
        if (!invitadoId.equals(invitacion.getInvitado().getUsuarioId())) {
            throw new GrupoNoAutorizadoException("Solo la persona invitada puede responder a la invitación.");
        }
        if (invitacion.getEstado() != EstadoInvitacionGrupo.PENDIENTE) {
            throw new GrupoConflictoException("La invitación ya fue respondida.");
        }
        return invitacion;
    }

    private boolean esMiembro(Grupo grupo, Long usuarioId) {
        return grupo.getUsuarios().stream()
                .anyMatch(miembro -> usuarioId.equals(miembro.getUsuarioId()));
    }

    private boolean tieneInvitacionPendiente(Long grupoId, Long usuarioId) {
        return invitacionGrupoRepository.existsByGrupo_GrupoIdAndInvitado_UsuarioIdAndEstado(
                grupoId,
                usuarioId,
                EstadoInvitacionGrupo.PENDIENTE
        );
    }

    private InvitacionGrupoResponse mapearInvitacion(InvitacionGrupo invitacion) {
        return new InvitacionGrupoResponse(
                invitacion.getInvitacionId(),
                invitacion.getGrupo().getGrupoId(),
                invitacion.getGrupo().getNombre(),
                mapearUsuario(invitacion.getInvitante()),
                mapearUsuario(invitacion.getInvitado()),
                invitacion.getEstado(),
                invitacion.getFechaCreacion()
        );
    }

    private UsuarioResponse mapearUsuario(Usuario usuario) {
        return new UsuarioResponse(
                usuario.getUsuarioId(),
                usuario.getNombre(),
                usuario.getApellidos(),
                usuario.getEmail()
        );
    }
}
