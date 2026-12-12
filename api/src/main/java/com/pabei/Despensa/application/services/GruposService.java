package com.pabei.Despensa.application.services;

import com.pabei.Despensa.domain.dto.GrupoResponse;
import com.pabei.Despensa.domain.dto.UsuarioResponse;
import com.pabei.Despensa.domain.exceptions.GrupoConflictoException;
import com.pabei.Despensa.domain.exceptions.GrupoNoAutorizadoException;
import com.pabei.Despensa.domain.exceptions.GrupoNoEncontradoException;
import com.pabei.Despensa.domain.exceptions.UsuarioNoEncontradoException;
import com.pabei.Despensa.domain.model.Grupo;
import com.pabei.Despensa.domain.model.Usuario;
import com.pabei.Despensa.domain.ports.GruposPort;
import com.pabei.Despensa.domain.repository.GrupoRepository;
import com.pabei.Despensa.domain.repository.InvitacionGrupoRepository;
import com.pabei.Despensa.domain.repository.ListaAncladaRepository;
import com.pabei.Despensa.domain.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class GruposService implements GruposPort {

    private static final Comparator<Usuario> POR_NOMBRE = Comparator
            .comparing(Usuario::getNombre, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(Usuario::getUsuarioId);

    private final GrupoRepository grupoRepository;
    private final UsuarioRepository usuarioRepository;
    private final InvitacionGrupoRepository invitacionGrupoRepository;
    private final ListaAncladaRepository listaAncladaRepository;

    @Override
    @Transactional(readOnly = true)
    public List<GrupoResponse> listarGrupos(Long usuarioId) {
        return grupoRepository.findGruposDelUsuario(usuarioId).stream()
                .map(this::mapearGrupo)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public GrupoResponse obtenerGrupo(Long grupoId, Long usuarioId) {
        return mapearGrupo(buscarGrupoDelMiembro(grupoId, usuarioId, "Solo los miembros del grupo pueden verlo."));
    }

    @Override
    public GrupoResponse crearGrupo(Long creadorId, String nombre, String descripcion) {
        Usuario creador = usuarioRepository.findById(creadorId)
                .orElseThrow(() -> new UsuarioNoEncontradoException(creadorId.toString()));

        String nombreLimpio = nombre.trim();
        if (grupoRepository.existsByNombreIgnoreCaseAndUsuariosUsuarioId(nombreLimpio, creadorId)) {
            throw new GrupoConflictoException("Ya perteneces a un grupo llamado \"" + nombreLimpio + "\".");
        }

        Grupo grupo = new Grupo();
        grupo.setNombre(nombreLimpio);
        grupo.setDescripcion(normalizarDescripcion(descripcion));
        grupo.agregarMiembro(creador);

        return mapearGrupo(grupoRepository.save(grupo));
    }

    @Override
    public GrupoResponse editarGrupo(Long grupoId, Long usuarioId, String nombre, String descripcion) {
        Grupo grupo = buscarGrupoDelMiembro(grupoId, usuarioId);

        String nombreLimpio = nombre.trim();
        if (grupoRepository.existsByNombreIgnoreCaseAndUsuariosUsuarioIdAndGrupoIdNot(nombreLimpio, usuarioId, grupoId)) {
            throw new GrupoConflictoException("Ya perteneces a otro grupo llamado \"" + nombreLimpio + "\".");
        }

        grupo.setNombre(nombreLimpio);
        grupo.setDescripcion(normalizarDescripcion(descripcion));
        return mapearGrupo(grupoRepository.save(grupo));
    }

    @Override
    public void salirDelGrupo(Long grupoId, Long usuarioId) {
        Grupo grupo = buscarGrupoDelMiembro(grupoId, usuarioId);
        Usuario usuario = grupo.getUsuarios().stream()
                .filter(miembro -> usuarioId.equals(miembro.getUsuarioId()))
                .findFirst()
                .orElseThrow();

        grupo.quitarMiembro(usuario);
        if (grupo.getUsuarios().isEmpty()) {
            // Sin miembros nadie podría volver a ver el grupo: se borra con sus listas y productos
            // (cascade) y antes lo que los referencia: sus invitaciones y los anclajes de sus listas.
            invitacionGrupoRepository.deleteAllByGrupo_GrupoId(grupoId);
            listaAncladaRepository.borrarAnclajesDeGrupo(grupoId);
            grupoRepository.delete(grupo);
        } else {
            // Quien sale ya no puede ver las listas del grupo: deja de tenerlas ancladas en su inicio.
            listaAncladaRepository.borrarAnclajesDelUsuarioEnGrupo(usuarioId, grupoId);
        }
    }

    private Grupo buscarGrupoDelMiembro(Long grupoId, Long usuarioId) {
        return buscarGrupoDelMiembro(grupoId, usuarioId, "Solo los miembros del grupo pueden modificarlo.");
    }

    private Grupo buscarGrupoDelMiembro(Long grupoId, Long usuarioId, String mensajeNoMiembro) {
        Grupo grupo = grupoRepository.findById(grupoId)
                .orElseThrow(() -> new GrupoNoEncontradoException(grupoId));
        boolean esMiembro = grupo.getUsuarios().stream()
                .anyMatch(miembro -> usuarioId.equals(miembro.getUsuarioId()));
        if (!esMiembro) {
            throw new GrupoNoAutorizadoException(mensajeNoMiembro);
        }
        return grupo;
    }

    private String normalizarDescripcion(String descripcion) {
        if (descripcion == null || descripcion.isBlank()) {
            return null;
        }
        return descripcion.trim();
    }

    private GrupoResponse mapearGrupo(Grupo grupo) {
        List<UsuarioResponse> miembros = grupo.getUsuarios().stream()
                .sorted(POR_NOMBRE)
                .map(this::mapearUsuario)
                .toList();
        return new GrupoResponse(
                grupo.getGrupoId(),
                grupo.getNombre(),
                grupo.getDescripcion(),
                grupo.getFechaCreacion(),
                miembros,
                grupo.getListas().size()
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
