package com.pabei.Despensa.infrastructure.controllers;

import com.pabei.Despensa.domain.dto.SugerenciaProductoResponse;
import com.pabei.Despensa.domain.exceptions.GrupoNoAutorizadoException;
import com.pabei.Despensa.domain.exceptions.ListaNoEncontradaException;
import com.pabei.Despensa.domain.model.OrigenSugerencia;
import com.pabei.Despensa.domain.ports.SugerenciasProductosPort;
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

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SugerenciasProductosValidationTest {

    private static final String URL = "/api/grupos/5/listas/3/productos/sugerencias";

    private final SugerenciasProductosPort sugerenciasPort = mock(SugerenciasProductosPort.class);
    private final LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
    private MockMvc mockMvc;

    @BeforeEach
    void configurarMockMvc() {
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new SugerenciasProductosController(sugerenciasPort))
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
    void devuelveLasSugerenciasDelUsuarioDelToken() throws Exception {
        when(sugerenciasPort.sugerirProductos(5L, 3L, 1L, "lec")).thenReturn(List.of(
                new SugerenciaProductoResponse("Leche de avena", OrigenSugerencia.HISTORIAL),
                new SugerenciaProductoResponse("Leche", OrigenSugerencia.CATALOGO)));

        mockMvc.perform(get(URL).param("texto", "lec"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Leche de avena"))
                .andExpect(jsonPath("$[0].origen").value("HISTORIAL"))
                .andExpect(jsonPath("$[1].origen").value("CATALOGO"));

        verify(sugerenciasPort).sugerirProductos(5L, 3L, 1L, "lec");
    }

    @Test
    void sinTextoSeBuscaConElTextoVacio() throws Exception {
        when(sugerenciasPort.sugerirProductos(5L, 3L, 1L, "")).thenReturn(List.of());

        mockMvc.perform(get(URL)).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void unTextoDemasiadoLargoOIdsNoPositivosDan400() throws Exception {
        mockMvc.perform(get(URL).param("texto", "a".repeat(101))).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/grupos/0/listas/3/productos/sugerencias").param("texto", "le"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/grupos/5/listas/-1/productos/sugerencias").param("texto", "le"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(sugerenciasPort);
    }

    @Test
    void erroresDelServicioSeTraducenAlCodigoHttp() throws Exception {
        when(sugerenciasPort.sugerirProductos(6L, 3L, 1L, "le")).thenThrow(new GrupoNoAutorizadoException("No eres miembro."));
        when(sugerenciasPort.sugerirProductos(5L, 9L, 1L, "le")).thenThrow(new ListaNoEncontradaException(9L));

        mockMvc.perform(get("/api/grupos/6/listas/3/productos/sugerencias").param("texto", "le"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/grupos/5/listas/9/productos/sugerencias").param("texto", "le"))
                .andExpect(status().isNotFound());
    }
}
