package com.pabei.Despensa.infrastructure.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Sugerencias al escribir un producto de extremo a extremo (seguridad + controlador + servicio + JPA sobre H2 + catálogo real). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SugerenciasProductosIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Test
    void sinTokenNoHaySugerencias() throws Exception {
        mockMvc.perform(get("/api/grupos/1/listas/1/productos/sugerencias").param("texto", "le"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sugiereElHistorialDelGrupoAntesQueElCatalogoYSoloASusMiembros() throws Exception {
        String tokenAna = registrar("ana.sugerencias@example.com", "Ana");
        String tokenBea = registrar("bea.sugerencias@example.com", "Bea");
        Integer casa = crearGrupo(tokenAna, "Casa");
        Integer compra = crearLista(tokenAna, casa, "Compra semanal");
        Integer fiesta = crearLista(tokenAna, casa, "Fiesta");

        // Lo apuntado en cualquier lista del grupo cuenta como historial.
        anadir(tokenAna, casa, fiesta, "Lechazo asado").andExpect(status().isCreated());
        anadir(tokenAna, casa, compra, "Leche").andExpect(status().isCreated());

        // En la lista de la fiesta, "Leche" sale del historial y va antes que el catálogo, sin
        // distinguir tildes ni mayúsculas. "Lechazo asado" no sale porque ya está por comprar ahí.
        sugerencias(tokenAna, casa, fiesta, "LÉCH")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Leche"))
                .andExpect(jsonPath("$[0].origen").value("HISTORIAL"))
                .andExpect(jsonPath("$[1].origen").value("CATALOGO"))
                .andExpect(jsonPath("$[*].nombre").value(hasItem("Lechuga")))
                .andExpect(jsonPath("$[*].nombre").value(not(hasItem("Lechazo asado"))));

        // En la lista de la compra es al revés: "Leche" ya está por comprar y el lechazo sí se propone.
        sugerencias(tokenAna, casa, compra, "lech")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Lechazo asado"))
                .andExpect(jsonPath("$[0].origen").value("HISTORIAL"))
                .andExpect(jsonPath("$[*].nombre").value(not(hasItem("Leche"))));

        // Los nombres con tildes llegan bien en UTF-8.
        sugerencias(tokenAna, casa, compra, "platan")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Plátanos"));

        // Con una sola letra aún no se sugiere nada.
        sugerencias(tokenAna, casa, compra, "l")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        // Bea no es miembro de Casa.
        sugerencias(tokenBea, casa, compra, "lech").andExpect(status().isForbidden());
    }

    private ResultActions sugerencias(String token, Integer grupoId, Integer listaId, String texto) throws Exception {
        return mockMvc.perform(get("/api/grupos/" + grupoId + "/listas/" + listaId + "/productos/sugerencias")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .param("texto", texto));
    }

    private ResultActions anadir(String token, Integer grupoId, Integer listaId, String nombre) throws Exception {
        return mockMvc.perform(post("/api/grupos/" + grupoId + "/listas/" + listaId + "/productos")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nombre": "%s"}
                        """.formatted(nombre)));
    }

    private Integer crearLista(String token, Integer grupoId, String nombre) throws Exception {
        String creada = mockMvc.perform(post("/api/grupos/" + grupoId + "/listas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "%s"}
                                """.formatted(nombre)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(creada, "$.listaId");
    }

    private Integer crearGrupo(String token, String nombre) throws Exception {
        String creado = mockMvc.perform(post("/api/grupos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "%s"}
                                """.formatted(nombre)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(creado, "$.grupoId");
    }

    private String registrar(String email, String nombre) throws Exception {
        String respuesta = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "%s", "apellidos": "Prueba", "email": "%s", "password": "secreta123"}
                                """.formatted(nombre, email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(respuesta, "$.token");
    }
}
