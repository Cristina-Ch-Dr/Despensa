package com.pabei.Despensa.infrastructure.controllers;

import com.pabei.Despensa.domain.dto.ListaInicioResponse;
import com.pabei.Despensa.domain.dto.ProductoVistaPreviaResponse;
import com.pabei.Despensa.domain.model.TipoLista;
import com.pabei.Despensa.domain.model.UnidadMedida;
import com.pabei.Despensa.domain.ports.InicioPort;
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

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InicioValidationTest {

    private final InicioPort inicioPort = mock(InicioPort.class);
    private MockMvc mockMvc;

    @BeforeEach
    void configurarMockMvc() {
        mockMvc = MockMvcBuilders.standaloneSetup(new InicioController(inicioPort))
                .setControllerAdvice(new ApiExceptionHandler())
                .setCustomArgumentResolvers(new UsuarioActualArgumentResolver())
                .build();

        Jwt jwt = Jwt.withTokenValue("token").header("alg", "HS256").subject("1").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void listasDelInicioUsaElUsuarioDelToken() throws Exception {
        when(inicioPort.listasDelInicio(1L)).thenReturn(List.of(new ListaInicioResponse(
                3L, 5L, "Casa", "Compra semanal", TipoLista.COMPRA, null, 4, 2, true,
                List.of(new ProductoVistaPreviaResponse(8L, "Leche", new BigDecimal("2"), UnidadMedida.L)))));

        mockMvc.perform(get("/api/inicio/listas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].listaId").value(3))
                .andExpect(jsonPath("$[0].nombreGrupo").value("Casa"))
                .andExpect(jsonPath("$[0].anclada").value(true))
                .andExpect(jsonPath("$[0].vistaPrevia[0].nombre").value("Leche"))
                .andExpect(jsonPath("$[0].vistaPrevia[0].unidad").value("L"));
    }
}
