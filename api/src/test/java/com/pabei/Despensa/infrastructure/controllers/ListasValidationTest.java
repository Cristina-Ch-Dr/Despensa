package com.pabei.Despensa.infrastructure.controllers;

import com.pabei.Despensa.domain.dto.ListaRequest;
import com.pabei.Despensa.domain.dto.ListaResponse;
import com.pabei.Despensa.domain.exceptions.GrupoNoAutorizadoException;
import com.pabei.Despensa.domain.exceptions.ListaConflictoException;
import com.pabei.Despensa.domain.exceptions.ListaNoEncontradaException;
import com.pabei.Despensa.domain.model.TipoLista;
import com.pabei.Despensa.domain.ports.ListasPort;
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

import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.doThrow;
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

class ListasValidationTest {

    private final ListasPort listasPort = mock(ListasPort.class);
    private final LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
    private MockMvc mockMvc;

    @BeforeEach
    void configurarMockMvc() {
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new ListasController(listasPort))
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
    void listarListasUsaElUsuarioDelToken() throws Exception {
        when(listasPort.listarListas(5L, 1L)).thenReturn(List.of(respuesta(TipoLista.EVENTO, LocalDate.of(2030, 6, 21))));

        mockMvc.perform(get("/api/grupos/5/listas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].listaId").value(3))
                .andExpect(jsonPath("$[0].tipo").value("EVENTO"))
                .andExpect(jsonPath("$[0].fechaEvento").value("2030-06-21"))
                .andExpect(jsonPath("$[0].productosPendientes").value(1));

        verify(listasPort).listarListas(5L, 1L);
    }

    @Test
    void verUnaListaUsaElUsuarioDelTokenYSinPermisoDa403() throws Exception {
        when(listasPort.verLista(5L, 3L, 1L)).thenReturn(respuesta(TipoLista.COMPRA, null));
        when(listasPort.verLista(6L, 3L, 1L)).thenThrow(new GrupoNoAutorizadoException("No eres miembro."));

        mockMvc.perform(get("/api/grupos/5/listas/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.listaId").value(3))
                .andExpect(jsonPath("$.productosTotales").exists());
        mockMvc.perform(get("/api/grupos/6/listas/3"))
                .andExpect(status().isForbidden());
    }

    @Test
    void crearEventoValidoDevuelve201() throws Exception {
        ListaRequest esperada = new ListaRequest("Barbacoa", "En el pueblo", TipoLista.EVENTO, LocalDate.of(2030, 6, 21));
        when(listasPort.crearLista(5L, 1L, esperada)).thenReturn(respuesta(TipoLista.EVENTO, LocalDate.of(2030, 6, 21)));

        mockMvc.perform(post("/api/grupos/5/listas")
                        .contentType("application/json")
                        .content("""
                                {"nombre": "Barbacoa", "descripcion": "En el pueblo", "tipo": "EVENTO", "fechaEvento": "2030-06-21"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.listaId").value(3));
    }

    @Test
    void crearListaSinNombreYConDescripcionLargaDevuelve400() throws Exception {
        mockMvc.perform(post("/api/grupos/5/listas")
                        .contentType("application/json")
                        .content("""
                                {"nombre": " ", "descripcion": "%s"}
                                """.formatted("b".repeat(256))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.length()").value(2));

        verifyNoInteractions(listasPort);
    }

    @Test
    void crearListaConNombreDemasiadoLargoDevuelve400() throws Exception {
        mockMvc.perform(post("/api/grupos/5/listas")
                        .contentType("application/json")
                        .content("""
                                {"nombre": "%s"}
                                """.formatted("a".repeat(51))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("nombre"));

        verifyNoInteractions(listasPort);
    }

    @Test
    void tipoOFechaConFormatoInvalidoDevuelven400() throws Exception {
        mockMvc.perform(post("/api/grupos/5/listas")
                        .contentType("application/json")
                        .content("""
                                {"nombre": "Barbacoa", "tipo": "FIESTA"}
                                """))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/grupos/5/listas")
                        .contentType("application/json")
                        .content("""
                                {"nombre": "Barbacoa", "tipo": "EVENTO", "fechaEvento": "21/06/2030"}
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(listasPort);
    }

    @Test
    void crearListaConNombreRepetidoDevuelve409() throws Exception {
        when(listasPort.crearLista(5L, 1L, new ListaRequest("Desayuno", null, null, null)))
                .thenThrow(new ListaConflictoException("Ya hay una lista llamada \"Desayuno\" en este grupo."));

        mockMvc.perform(post("/api/grupos/5/listas")
                        .contentType("application/json")
                        .content("""
                                {"nombre": "Desayuno"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ya hay una lista llamada \"Desayuno\" en este grupo."));
    }

    @Test
    void verListasDeUnGrupoAjenoDevuelve403() throws Exception {
        when(listasPort.listarListas(5L, 1L))
                .thenThrow(new GrupoNoAutorizadoException("Solo los miembros del grupo pueden ver y gestionar sus listas."));

        mockMvc.perform(get("/api/grupos/5/listas"))
                .andExpect(status().isForbidden());
    }

    @Test
    void editarListaValidaDevuelveLaListaActualizada() throws Exception {
        when(listasPort.editarLista(5L, 3L, 1L, new ListaRequest("Compra", null, TipoLista.COMPRA, null)))
                .thenReturn(respuesta(TipoLista.COMPRA, null));

        mockMvc.perform(put("/api/grupos/5/listas/3")
                        .contentType("application/json")
                        .content("""
                                {"nombre": "Compra", "tipo": "COMPRA"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("COMPRA"));
    }

    @Test
    void editarListaConIdNoPositivoDevuelve400() throws Exception {
        mockMvc.perform(put("/api/grupos/5/listas/0")
                        .contentType("application/json")
                        .content("""
                                {"nombre": "Compra"}
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(listasPort);
    }

    @Test
    void borrarListaDevuelve204() throws Exception {
        mockMvc.perform(delete("/api/grupos/5/listas/3"))
                .andExpect(status().isNoContent());

        verify(listasPort).borrarLista(5L, 3L, 1L);
    }

    @Test
    void borrarUnaListaQueNoEstaEnElGrupoDevuelve404() throws Exception {
        doThrow(new ListaNoEncontradaException(3L)).when(listasPort).borrarLista(5L, 3L, 1L);

        mockMvc.perform(delete("/api/grupos/5/listas/3"))
                .andExpect(status().isNotFound());
    }

    @Test
    void anclarYDesanclarDevuelven204ConElUsuarioDelToken() throws Exception {
        mockMvc.perform(put("/api/grupos/5/listas/3/anclaje"))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/grupos/5/listas/3/anclaje"))
                .andExpect(status().isNoContent());

        verify(listasPort).anclarLista(5L, 3L, 1L);
        verify(listasPort).desanclarLista(5L, 3L, 1L);
    }

    @Test
    void anclarConIdNoPositivoDevuelve400() throws Exception {
        mockMvc.perform(put("/api/grupos/5/listas/0/anclaje"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(delete("/api/grupos/-1/listas/3/anclaje"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(listasPort);
    }

    @Test
    void anclarUnaListaDeUnGrupoAjenoDevuelve403() throws Exception {
        doThrow(new GrupoNoAutorizadoException("Solo los miembros del grupo pueden ver y gestionar sus listas."))
                .when(listasPort).anclarLista(5L, 3L, 1L);

        mockMvc.perform(put("/api/grupos/5/listas/3/anclaje"))
                .andExpect(status().isForbidden());
    }

    private ListaResponse respuesta(TipoLista tipo, LocalDate fechaEvento) {
        return new ListaResponse(3L, 5L, "Barbacoa", null, tipo, fechaEvento, null, 2, 1, false);
    }
}
