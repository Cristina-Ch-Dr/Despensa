package com.pabei.Despensa.infrastructure.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Crear y listar grupos de extremo a extremo (seguridad + controlador + servicio + JPA sobre H2).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class GruposIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void sinTokenNoSePuedenVerNiCrearGrupos() throws Exception {
        mockMvc.perform(get("/api/grupos")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/grupos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "Casa"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void elCreadorEsMiembroYSoloVeSusGrupos() throws Exception {
        String tokenAna = registrar("ana.grupos@example.com");
        String tokenBea = registrar("bea.grupos@example.com");

        String creado = mockMvc.perform(post("/api/grupos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAna)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "Casa", "descripcion": "La compra de casa"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Casa"))
                .andExpect(jsonPath("$.fechaCreacion").exists())
                .andExpect(jsonPath("$.miembros", hasSize(1)))
                .andExpect(jsonPath("$.miembros[0].email").value("ana.grupos@example.com"))
                .andExpect(jsonPath("$.numeroListas").value(0))
                .andReturn().getResponse().getContentAsString();
        Integer anaId = JsonPath.read(creado, "$.miembros[0].usuarioId");

        mockMvc.perform(get("/api/grupos").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAna))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].nombre").value("Casa"))
                .andExpect(jsonPath("$[0].miembros[0].usuarioId").value(anaId));

        // Bea no es miembro: no ve el grupo de Ana.
        mockMvc.perform(get("/api/grupos").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBea))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // El nombre solo tiene que ser único entre los grupos de cada usuario.
        mockMvc.perform(post("/api/grupos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAna)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "casa"}
                                """))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/grupos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBea)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "Casa"}
                                """))
                .andExpect(status().isCreated());
    }

    private String registrar(String email) throws Exception {
        String respuesta = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "Test", "apellidos": "Prueba", "email": "%s", "password": "secreta123"}
                                """.formatted(email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(respuesta, "$.token");
    }
}
