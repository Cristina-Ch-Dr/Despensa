package com.pabei.Despensa.infrastructure.integration;

import com.pabei.Despensa.domain.model.Usuario;
import com.pabei.Despensa.domain.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * El email identifica al usuario: no puede haber dos cuentas con el mismo, sin importar mayúsculas
 * ni espacios (registro + login + JPA sobre H2).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class EmailUnicoIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Test
    void elEmailSeGuardaNormalizado() throws Exception {
        registrar("Ana.Unica@Example.COM")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.usuario.email").value("ana.unica@example.com"));

        assertEquals(1, usuarioRepository.findAll().stream()
                .filter(usuario -> usuario.getEmail().equals("ana.unica@example.com"))
                .count());
    }

    @Test
    void registrarDosVecesElMismoEmailDevuelve409() throws Exception {
        registrar("bea.unica@example.com").andExpect(status().isCreated());

        registrar("bea.unica@example.com")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("El usuario con email bea.unica@example.com ya existe"));
    }

    @Test
    void registrarElMismoEmailConOtrasMayusculasDevuelve409() throws Exception {
        registrar("carlos.unico@example.com").andExpect(status().isCreated());

        registrar("Carlos.Unico@EXAMPLE.com").andExpect(status().isConflict());
    }

    @Test
    void sePuedeIniciarSesionEscribiendoElEmailConOtrasMayusculas() throws Exception {
        registrar("dani.unico@example.com").andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "Dani.Unico@Example.com", "password": "secreta123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.email").value("dani.unico@example.com"));
    }

    @Test
    void laBaseDeDatosRechazaUnEmailDuplicadoAunqueSeSalteElServicio() {
        usuarioRepository.saveAndFlush(usuario("eva.unica@example.com"));

        assertThrows(
                DataIntegrityViolationException.class,
                () -> usuarioRepository.saveAndFlush(usuario("EVA.unica@example.com"))
        );
    }

    private ResultActions registrar(String email) throws Exception {
        return mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nombre": "Test", "apellidos": "Prueba", "email": "%s", "password": "secreta123"}
                        """.formatted(email)));
    }

    private Usuario usuario(String email) {
        Usuario usuario = new Usuario();
        usuario.setNombre("Test");
        usuario.setApellidos("Prueba");
        usuario.setEmail(email);
        usuario.setPassword("no-importa");
        return usuario;
    }
}
