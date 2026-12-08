package com.pabei.Despensa.infrastructure.controllers;

import com.pabei.Despensa.domain.dto.GrupoResponse;
import com.pabei.Despensa.domain.exceptions.GrupoConflictoException;
import com.pabei.Despensa.domain.exceptions.GrupoNoAutorizadoException;
import com.pabei.Despensa.domain.ports.GruposPort;
import com.pabei.Despensa.infrastructure.exceptions.ApiExceptionHandler;
import com.pabei.Despensa.infrastructure.security.UsuarioActualArgumentResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.util.List;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GruposValidationTest {

    private final GruposPort gruposPort = mock(GruposPort.class);
    private final LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
    private MockMvc mockMvc;

    @BeforeEach
    void configurarMockMvc() {
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new GruposController(gruposPort))
                .setControllerAdvice(new ApiExceptionHandler())
                .setCustomArgumentResolvers(new UsuarioActualArgumentResolver())
                .setValidator(validator)
                .build();

        Jwt jwt = Jwt.withTokenValue("token").header("alg", "HS256").subject("1").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void limpiar() {
        validator.close();
        SecurityContextHolder.clearContext();
    }

    @Test
    void listarGruposUsaElUsuarioDelToken() throws Exception {
        when(gruposPort.listarGrupos(1L)).thenReturn(List.of(
                new GrupoResponse(5L, "Casa", null, null, List.of(), 0)
        ));

        mockMvc.perform(get("/api/grupos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].grupoId").value(5))
                .andExpect(jsonPath("$[0].nombre").value("Casa"));

        verify(gruposPort).listarGrupos(1L);
    }

    @Test
    void obtenerGrupoDevuelveElGrupoYSinSerMiembroDa403() throws Exception {
        when(gruposPort.obtenerGrupo(5L, 1L)).thenReturn(new GrupoResponse(5L, "Casa", null, null, List.of(), 2));
        when(gruposPort.obtenerGrupo(6L, 1L)).thenThrow(new GrupoNoAutorizadoException("Solo los miembros del grupo pueden verlo."));

        mockMvc.perform(get("/api/grupos/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numeroListas").value(2));
        mockMvc.perform(get("/api/grupos/6"))
                .andExpect(status().isForbidden());
    }

    @Test
    void crearGrupoValidoDevuelve201() throws Exception {
        when(gruposPort.crearGrupo(1L, "Casa", "La compra de casa")).thenReturn(
                new GrupoResponse(5L, "Casa", "La compra de casa", null, List.of(), 0)
        );

        mockMvc.perform(post("/api/grupos")
                        .contentType("application/json")
                        .content("""
                                {"nombre": "Casa", "descripcion": "La compra de casa"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.grupoId").value(5));
    }

    @Test
    void crearGrupoSinNombreDevuelve400YErrorDeCampo() throws Exception {
        mockMvc.perform(post("/api/grupos")
                        .contentType("application/json")
                        .content("""
                                {"nombre": "   "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.length()").value(1))
                .andExpect(jsonPath("$.errores[0].campo").value("nombre"));

        verifyNoInteractions(gruposPort);
    }

    @Test
    void crearGrupoConCamposDemasiadoLargosDevuelve400() throws Exception {
        mockMvc.perform(post("/api/grupos")
                        .contentType("application/json")
                        .content("""
                                {"nombre": "%s", "descripcion": "%s"}
                                """.formatted("a".repeat(51), "b".repeat(256))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.length()").value(2));

        verifyNoInteractions(gruposPort);
    }

    @Test
    void crearGrupoConNombreRepetidoDevuelve409() throws Exception {
        when(gruposPort.crearGrupo(1L, "Casa", null))
                .thenThrow(new GrupoConflictoException("Ya perteneces a un grupo llamado \"Casa\"."));

        mockMvc.perform(post("/api/grupos")
                        .contentType("application/json")
                        .content("""
                                {"nombre": "Casa"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ya perteneces a un grupo llamado \"Casa\"."));
    }

    @Test
    void editarGrupoValidoDevuelveElGrupoActualizado() throws Exception {
        when(gruposPort.editarGrupo(5L, 1L, "Piso", "Compartido")).thenReturn(
                new GrupoResponse(5L, "Piso", "Compartido", null, List.of(), 0)
        );

        mockMvc.perform(put("/api/grupos/5")
                        .contentType("application/json")
                        .content("""
                                {"nombre": "Piso", "descripcion": "Compartido"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Piso"));
    }

    @Test
    void editarGrupoSinNombreDevuelve400YErrorDeCampo() throws Exception {
        mockMvc.perform(put("/api/grupos/5")
                        .contentType("application/json")
                        .content("""
                                {"nombre": "", "descripcion": "%s"}
                                """.formatted("b".repeat(256))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.length()").value(2));

        verifyNoInteractions(gruposPort);
    }

    @Test
    void editarGrupoConIdNoPositivoDevuelve400() throws Exception {
        mockMvc.perform(put("/api/grupos/0")
                        .contentType("application/json")
                        .content("""
                                {"nombre": "Piso"}
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(gruposPort);
    }

    @Test
    void salirDelGrupoDevuelve204() throws Exception {
        mockMvc.perform(post("/api/grupos/5/salir"))
                .andExpect(status().isNoContent());

        verify(gruposPort).salirDelGrupo(5L, 1L);
    }

    @Test
    void salirDeUnGrupoAjenoDevuelve403() throws Exception {
        doThrow(new GrupoNoAutorizadoException("Solo los miembros del grupo pueden modificarlo."))
                .when(gruposPort).salirDelGrupo(5L, 1L);

        mockMvc.perform(post("/api/grupos/5/salir"))
                .andExpect(status().isForbidden());
    }
}
