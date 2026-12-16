package com.pabei.Despensa.infrastructure.controllers;

import com.pabei.Despensa.domain.dto.ProductoRequest;
import com.pabei.Despensa.domain.dto.ProductoResponse;
import com.pabei.Despensa.domain.dto.UsuarioResponse;
import com.pabei.Despensa.domain.exceptions.GrupoNoAutorizadoException;
import com.pabei.Despensa.domain.exceptions.ListaNoEncontradaException;
import com.pabei.Despensa.domain.exceptions.ProductoConflictoException;
import com.pabei.Despensa.domain.exceptions.ProductoNoEncontradoException;
import com.pabei.Despensa.domain.model.UnidadMedida;
import com.pabei.Despensa.domain.ports.ProductosPort;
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

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProductosValidationTest {

    private final ProductosPort productosPort = mock(ProductosPort.class);
    private final LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
    private MockMvc mockMvc;

    @BeforeEach
    void configurarMockMvc() {
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new ProductosController(productosPort))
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
    void listarProductosUsaElUsuarioDelToken() throws Exception {
        when(productosPort.listarProductos(5L, 3L, 1L)).thenReturn(List.of(respuesta()));

        mockMvc.perform(get("/api/grupos/5/listas/3/productos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].productoId").value(20))
                .andExpect(jsonPath("$[0].cantidad").value(1.5))
                .andExpect(jsonPath("$[0].unidad").value("KG"))
                .andExpect(jsonPath("$[0].creadoPor.nombre").value("Ana"));

        verify(productosPort).listarProductos(5L, 3L, 1L);
    }

    @Test
    void anadirUnProductoValidoDevuelve201() throws Exception {
        ProductoRequest esperada = new ProductoRequest("Naranjas", new BigDecimal("1.5"), UnidadMedida.KG, "De zumo");
        when(productosPort.anadirProducto(5L, 3L, 1L, esperada)).thenReturn(respuesta());

        mockMvc.perform(post("/api/grupos/5/listas/3/productos")
                        .contentType("application/json")
                        .content("""
                                {"nombre": "Naranjas", "cantidad": 1.5, "unidad": "KG", "nota": "De zumo"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productoId").value(20));
    }

    @Test
    void anadirSinNombreOConDatosInvalidosDa400() throws Exception {
        String[] cuerposInvalidos = {
                """
                {"nombre": "   "}
                """,
                """
                {"nombre": "%s"}
                """.formatted("a".repeat(101)),
                """
                {"nombre": "Leche", "cantidad": 0}
                """,
                """
                {"nombre": "Leche", "cantidad": -2}
                """,
                """
                {"nombre": "Leche", "cantidad": 1.2345}
                """,
                """
                {"nombre": "Leche", "cantidad": 10000}
                """,
                """
                {"nombre": "Leche", "unidad": "BARRILES"}
                """,
                """
                {"nombre": "Leche", "nota": "%s"}
                """.formatted("n".repeat(256))
        };

        for (String cuerpo : cuerposInvalidos) {
            mockMvc.perform(post("/api/grupos/5/listas/3/productos")
                            .contentType("application/json")
                            .content(cuerpo))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(productosPort);
    }

    @Test
    void idsNoPositivosDan400() throws Exception {
        mockMvc.perform(get("/api/grupos/0/listas/3/productos")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/grupos/5/listas/-1/productos")).andExpect(status().isBadRequest());
        verifyNoInteractions(productosPort);
    }

    @Test
    void erroresDelServicioSeTraducenAlCodigoHttp() throws Exception {
        ProductoRequest leche = new ProductoRequest("Leche", null, null, null);
        when(productosPort.anadirProducto(5L, 3L, 1L, leche))
                .thenThrow(new ProductoConflictoException("\"Leche\" ya está apuntado en esta lista."));
        when(productosPort.listarProductos(5L, 9L, 1L)).thenThrow(new ListaNoEncontradaException(9L));
        when(productosPort.listarProductos(6L, 3L, 1L)).thenThrow(new GrupoNoAutorizadoException("No eres miembro."));

        mockMvc.perform(post("/api/grupos/5/listas/3/productos")
                        .contentType("application/json")
                        .content("""
                                {"nombre": "Leche"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("\"Leche\" ya está apuntado en esta lista."));
        mockMvc.perform(get("/api/grupos/5/listas/9/productos")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/grupos/6/listas/3/productos")).andExpect(status().isForbidden());
    }

    @Test
    void editarMarcarDesmarcarQuitarYVaciarUsanElUsuarioDelToken() throws Exception {
        ProductoRequest editada = new ProductoRequest("Naranjas", new BigDecimal("2"), UnidadMedida.KG, null);
        when(productosPort.editarProducto(5L, 3L, 20L, 1L, editada)).thenReturn(respuesta());
        when(productosPort.marcarComprado(5L, 3L, 20L, 1L)).thenReturn(respuesta());
        when(productosPort.desmarcarComprado(5L, 3L, 20L, 1L)).thenReturn(respuesta());

        mockMvc.perform(put("/api/grupos/5/listas/3/productos/20")
                        .contentType("application/json")
                        .content("""
                                {"nombre": "Naranjas", "cantidad": 2, "unidad": "KG"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productoId").value(20));
        mockMvc.perform(put("/api/grupos/5/listas/3/productos/20/comprado")).andExpect(status().isOk());
        mockMvc.perform(delete("/api/grupos/5/listas/3/productos/20/comprado")).andExpect(status().isOk());
        mockMvc.perform(delete("/api/grupos/5/listas/3/productos/20")).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/grupos/5/listas/3/productos/comprados")).andExpect(status().isNoContent());

        verify(productosPort).editarProducto(5L, 3L, 20L, 1L, editada);
        verify(productosPort).marcarComprado(5L, 3L, 20L, 1L);
        verify(productosPort).desmarcarComprado(5L, 3L, 20L, 1L);
        verify(productosPort).quitarProducto(5L, 3L, 20L, 1L);
        verify(productosPort).vaciarComprados(5L, 3L, 1L);
    }

    @Test
    void editarConDatosInvalidosOIdsNoPositivosDa400() throws Exception {
        mockMvc.perform(put("/api/grupos/5/listas/3/productos/20")
                        .contentType("application/json")
                        .content("""
                                {"nombre": " ", "cantidad": 0}
                                """))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/grupos/5/listas/3/productos/0/comprado")).andExpect(status().isBadRequest());
        mockMvc.perform(delete("/api/grupos/5/listas/3/productos/-4")).andExpect(status().isBadRequest());
        verifyNoInteractions(productosPort);
    }

    @Test
    void unProductoQueNoEstaEnLaListaDa404() throws Exception {
        when(productosPort.marcarComprado(5L, 3L, 99L, 1L)).thenThrow(new ProductoNoEncontradoException(99L));

        mockMvc.perform(put("/api/grupos/5/listas/3/productos/99/comprado"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("No se encontró el producto con ID 99"));
    }

    private ProductoResponse respuesta() {
        UsuarioResponse ana = new UsuarioResponse(1L, "Ana", "Prueba", "ana@example.com");
        return new ProductoResponse(20L, 3L, "Naranjas", new BigDecimal("1.5"), UnidadMedida.KG, "De zumo",
                false, ana, null, null, null);
    }
}
