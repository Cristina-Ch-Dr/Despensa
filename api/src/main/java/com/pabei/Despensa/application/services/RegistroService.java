package com.pabei.Despensa.application.services;

import com.pabei.Despensa.domain.dto.RegistroRequest;
import com.pabei.Despensa.domain.dto.UsuarioResponse;
import com.pabei.Despensa.domain.exceptions.ContrasenasNoCoincidentesException;
import com.pabei.Despensa.domain.exceptions.UsuarioYaExisteException;
import com.pabei.Despensa.domain.model.Usuario;
import com.pabei.Despensa.domain.ports.RegistroPort;
import com.pabei.Despensa.domain.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class RegistroService implements RegistroPort {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public UsuarioResponse registrar(RegistroRequest request) {
        String email = Usuario.normalizarEmail(request.getEmail());
        validarEmailNoExiste(email);

        Usuario usuario = crearUsuario(request);
        return mapearAResponse(guardar(usuario, email));
    }

    private void validarEmailNoExiste(String email) {
        if (usuarioRepository.existsByEmail(email)) {
            throw new UsuarioYaExisteException(email);
        }
    }

    /**
     * La comprobación previa no basta si dos registros con el mismo email llegan a la vez: en ese caso
     * es la restricción única de la base de datos la que lo impide, y se responde igual que si ya existiera.
     */
    private Usuario guardar(Usuario usuario, String email) {
        try {
            return usuarioRepository.saveAndFlush(usuario);
        } catch (DataIntegrityViolationException exception) {
            throw new UsuarioYaExisteException(email);
        }
    }

    private Usuario crearUsuario(RegistroRequest request) {
        Usuario usuario = new Usuario();
        usuario.setNombre(request.getNombre());
        usuario.setApellidos(request.getApellidos());
        usuario.setEmail(request.getEmail());
        usuario.setPassword(passwordEncoder.encode(request.getPassword()));
        return usuario;
    }

    private UsuarioResponse mapearAResponse(Usuario usuario) {
        return new UsuarioResponse(
                usuario.getUsuarioId(),
                usuario.getNombre(),
                usuario.getApellidos(),
                usuario.getEmail()
        );
    }
}
