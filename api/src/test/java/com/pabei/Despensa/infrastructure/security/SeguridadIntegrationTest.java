package com.pabei.Despensa.infrastructure.security;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Prueba la seguridad de extremo a extremo (filtros de Spring Security + controladores + JPA sobre H2).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SeguridadIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void sinTokenLaApiDevuelve401ConProblemDetail() throws Exception {
        mockMvc.perform(get("/api/amigos"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value("Necesitas iniciar sesión para acceder a este recurso."));
    }

    @Test
    void conTokenManipuladoLaApiDevuelve401() throws Exception {
        String token = registrar("ana@example.com");
        String manipulado = token.substring(0, token.length() - 4) + "AAAA";

        mockMvc.perform(get("/api/amigos").header(HttpHeaders.AUTHORIZATION, "Bearer " + manipulado))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("La sesión no es válida o ha caducado. Vuelve a iniciar sesión."));
    }

    @Test
    void registroYLoginDevuelvenTokenValido() throws Exception {
        registrar("ana@example.com");

        String token = JsonPath.read(mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "ana@example.com", "password": "secreta123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.email").value("ana@example.com"))
                .andExpect(jsonPath("$.expiraEn").exists())
                .andReturn().getResponse().getContentAsString(), "$.token");

        mockMvc.perform(get("/api/amigos").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void loginConPasswordIncorrectaDevuelve401() throws Exception {
        registrar("ana@example.com");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "ana@example.com", "password": "otra"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void elUsuarioSeTomaDelTokenYNoDelCliente() throws Exception {
        String tokenAna = registrar("ana@example.com");
        String tokenBea = registrar("bea@example.com");
        String tokenCarlos = registrar("carlos@example.com");

        // Ana envía una solicitud a Bea: el solicitante sale del token de Ana.
        Integer solicitudId = JsonPath.read(mockMvc.perform(post("/api/amigos/solicitudes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAna)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"emailDestinatario": "bea@example.com"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.solicitante.email").value("ana@example.com"))
                .andReturn().getResponse().getContentAsString(), "$.solicitudId");

        // Carlos no puede aceptarla ni cancelarla en nombre de otros.
        mockMvc.perform(post("/api/amigos/solicitudes/{id}/aceptar", solicitudId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenCarlos))
                .andExpect(status().isBadRequest());
        mockMvc.perform(delete("/api/amigos/solicitudes/{id}", solicitudId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenCarlos))
                .andExpect(status().isBadRequest());

        // Bea la acepta con su propio token y ambas pasan a ser amigas.
        mockMvc.perform(post("/api/amigos/solicitudes/{id}/aceptar", solicitudId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBea))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ACEPTADA"));

        mockMvc.perform(get("/api/amigos").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAna))
                .andExpect(jsonPath("$[0].email").value("bea@example.com"));
        // Un usuarioId enviado por el cliente se ignora: Carlos sigue viendo solo sus amigos.
        mockMvc.perform(get("/api/amigos").param("usuarioId", "1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenCarlos))
                .andExpect(jsonPath("$", hasSize(0)));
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
