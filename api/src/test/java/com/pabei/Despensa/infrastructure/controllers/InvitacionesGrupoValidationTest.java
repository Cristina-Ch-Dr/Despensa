package com.pabei.Despensa.infrastructure.controllers;

import com.pabei.Despensa.domain.dto.InvitacionGrupoResponse;
import com.pabei.Despensa.domain.exceptions.GrupoNoAutorizadoException;
import com.pabei.Despensa.domain.exceptions.InvitacionGrupoNoEncontradaException;
import com.pabei.Despensa.domain.model.EstadoInvitacionGrupo;
import com.pabei.Despensa.domain.ports.InvitacionesGrupoPort;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InvitacionesGrupoValidationTest {

    private final InvitacionesGrupoPort port = mock(InvitacionesGrupoPort.class);
    private final LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
    private MockMvc mockMvc;

    @BeforeEach
    void configurarMockMvc() {
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new InvitacionesGrupoController(port))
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
    void invitarAmigosValidoDevuelve201() throws Exception {
        when(port.invitarAmigos(5L, 1L, List.of(2L, 3L))).thenReturn(List.of(invitacion(9L)));

        mockMvc.perform(post("/api/grupos/5/invitaciones")
                        .contentType("application/json")
                        .content("""
                                {"amigosIds": [2, 3]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].invitacionId").value(9))
                .andExpect(jsonPath("$[0].estado").value("PENDIENTE"));

        verify(port).invitarAmigos(5L, 1L, List.of(2L, 3L));
    }

    @Test
    void invitarSinAmigosDevuelve400() throws Exception {
        mockMvc.perform(post("/api/grupos/5/invitaciones")
                        .contentType("application/json")
                        .content("""
                                {"amigosIds": []}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("amigosIds"));

        verifyNoInteractions(port);
    }

    @Test
    void invitarConIdNuloDevuelve400() throws Exception {
        mockMvc.perform(post("/api/grupos/5/invitaciones")
                        .contentType("application/json")
                        .content("""
                                {"amigosIds": [null]}
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(port);
    }

    @Test
    void invitarSinSerMiembroDevuelve403() throws Exception {
        when(port.invitarAmigos(5L, 1L, List.of(2L)))
                .thenThrow(new GrupoNoAutorizadoException("Solo los miembros del grupo pueden gestionar sus invitaciones."));

        mockMvc.perform(post("/api/grupos/5/invitaciones")
                        .contentType("application/json")
                        .content("""
                                {"amigosIds": [2]}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void listarRecibidasUsaElUsuarioDelToken() throws Exception {
        when(port.listarPendientesRecibidas(1L)).thenReturn(List.of(invitacion(9L)));

        mockMvc.perform(get("/api/grupos/invitaciones"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombreGrupo").value("Casa"));
    }

    @Test
    void aceptarInvitacionInexistenteDevuelve404() throws Exception {
        when(port.aceptarInvitacion(9L, 1L)).thenThrow(new InvitacionGrupoNoEncontradaException(9L));

        mockMvc.perform(post("/api/grupos/invitaciones/9/aceptar"))
                .andExpect(status().isNotFound());
    }

    @Test
    void responderConIdNoPositivoDevuelve400() throws Exception {
        mockMvc.perform(post("/api/grupos/invitaciones/0/rechazar"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(port);
    }

    @Test
    void cancelarInvitacionDevuelve204() throws Exception {
        mockMvc.perform(delete("/api/grupos/invitaciones/9"))
                .andExpect(status().isNoContent());

        verify(port).cancelarInvitacion(9L, 1L);
    }

    @Test
    void cancelarInvitacionInexistenteDevuelve404() throws Exception {
        doThrow(new InvitacionGrupoNoEncontradaException(9L)).when(port).cancelarInvitacion(9L, 1L);

        mockMvc.perform(delete("/api/grupos/invitaciones/9"))
                .andExpect(status().isNotFound());
    }

    @Test
    void cancelarInvitacionConIdNoPositivoDevuelve400() throws Exception {
        mockMvc.perform(delete("/api/grupos/invitaciones/-1"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(port);
    }

    private InvitacionGrupoResponse invitacion(Long id) {
        return new InvitacionGrupoResponse(id, 5L, "Casa", null, null, EstadoInvitacionGrupo.PENDIENTE, null);
    }
}
