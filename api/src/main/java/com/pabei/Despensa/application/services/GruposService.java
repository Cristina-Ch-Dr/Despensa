package com.pabei.Despensa.application.services;

import com.pabei.Despensa.domain.dto.GrupoResponse;
import com.pabei.Despensa.domain.dto.UsuarioResponse;
import com.pabei.Despensa.domain.exceptions.GrupoConflictoException;
import com.pabei.Despensa.domain.exceptions.UsuarioNoEncontradoException;
import com.pabei.Despensa.domain.model.Grupo;
import com.pabei.Despensa.domain.model.Usuario;
import com.pabei.Despensa.domain.ports.GruposPort;
import com.pabei.Despensa.domain.repository.GrupoRepository;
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

    @Override
    @Transactional(readOnly = true)
    public List<GrupoResponse> listarGrupos(Long usuarioId) {
        return grupoRepository.findGruposDelUsuario(usuarioId).stream()
                .map(this::mapearGrupo)
                .toList();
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
