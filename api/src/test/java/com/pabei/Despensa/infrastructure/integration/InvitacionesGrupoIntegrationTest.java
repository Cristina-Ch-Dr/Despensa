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

import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Invitar amigos a un grupo y responder a la invitación de extremo a extremo
 * (seguridad + controlador + servicio + JPA sobre H2).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class InvitacionesGrupoIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void sinTokenNoSePuedenVerNiEnviarInvitaciones() throws Exception {
        mockMvc.perform(get("/api/grupos/invitaciones")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/grupos/1/invitaciones")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amigosIds": [2]}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void elAmigoSoloEntraAlGrupoAlAceptarLaInvitacion() throws Exception {
        String tokenAna = registrar("ana.invita@example.com");
        String tokenBea = registrar("bea.invita@example.com");
        String tokenCarla = registrar("carla.invita@example.com");
        hacerAmigos(tokenAna, tokenBea, "bea.invita@example.com");
        hacerAmigos(tokenBea, tokenCarla, "carla.invita@example.com");
        Integer beaId = usuarioId(tokenAna, "bea.invita@example.com");
        Integer carlaId = usuarioId(tokenBea, "carla.invita@example.com");
        Integer grupoId = crearGrupo(tokenAna, "Piso");

        // Carla no es miembro: no puede invitar ni ver las invitaciones del grupo.
        invitar(tokenCarla, grupoId, carlaId).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/grupos/" + grupoId + "/invitaciones")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenCarla))
                .andExpect(status().isForbidden());
        // Carla no es amiga de Ana.
        invitar(tokenAna, grupoId, carlaId).andExpect(status().isBadRequest());

        String enviada = invitar(tokenAna, grupoId, beaId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].estado").value("PENDIENTE"))
                .andReturn().getResponse().getContentAsString();
        Integer invitacionId = JsonPath.read(enviada, "$[0].invitacionId");
        invitar(tokenAna, grupoId, beaId).andExpect(status().isConflict());

        mockMvc.perform(get("/api/grupos/" + grupoId + "/invitaciones")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAna))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].invitado.usuarioId").value(beaId));

        // Antes de aceptar, Bea ve la invitación pero aún no el grupo.
        mockMvc.perform(get("/api/grupos").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBea))
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/grupos/invitaciones").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBea))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].nombreGrupo").value("Piso"))
                .andExpect(jsonPath("$[0].invitante.email").value("ana.invita@example.com"));

        // Solo la invitada puede responder.
        responder(tokenAna, invitacionId, "aceptar").andExpect(status().isForbidden());
        responder(tokenBea, invitacionId, "aceptar")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ACEPTADA"));
        responder(tokenBea, invitacionId, "rechazar").andExpect(status().isConflict());

        mockMvc.perform(get("/api/grupos").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBea))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].miembros", hasSize(2)));
        mockMvc.perform(get("/api/grupos/invitaciones").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBea))
                .andExpect(jsonPath("$", hasSize(0)));

        // Bea ya es miembro y tiene el mismo poder: invita a su amiga Carla, que rechaza.
        String paraCarla = invitar(tokenBea, grupoId, carlaId)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Integer invitacionCarla = JsonPath.read(paraCarla, "$[0].invitacionId");
        responder(tokenCarla, invitacionCarla, "rechazar")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("RECHAZADA"));
        mockMvc.perform(get("/api/grupos").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenCarla))
                .andExpect(jsonPath("$", hasSize(0)));

        invitar(tokenAna, 999999, beaId).andExpect(status().isNotFound());
        responder(tokenBea, 999999, "aceptar").andExpect(status().isNotFound());
    }

    private ResultActions invitar(String token, Integer grupoId, Integer amigoId) throws Exception {
        return mockMvc.perform(post("/api/grupos/" + grupoId + "/invitaciones")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"amigosIds": [%d]}
                        """.formatted(amigoId)));
    }

    private ResultActions responder(String token, Integer invitacionId, String accion) throws Exception {
        return mockMvc.perform(post("/api/grupos/invitaciones/" + invitacionId + "/" + accion)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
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

    private void hacerAmigos(String tokenSolicitante, String tokenDestinatario, String emailDestinatario)
            throws Exception {
        String solicitud = mockMvc.perform(post("/api/amigos/solicitudes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenSolicitante)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"emailDestinatario": "%s"}
                                """.formatted(emailDestinatario)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Integer solicitudId = JsonPath.read(solicitud, "$.solicitudId");
        mockMvc.perform(post("/api/amigos/solicitudes/" + solicitudId + "/aceptar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenDestinatario))
                .andExpect(status().isOk());
    }

    private Integer usuarioId(String tokenAmigo, String email) throws Exception {
        String amigos = mockMvc.perform(get("/api/amigos").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAmigo))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(amigos, "$[?(@.email == '%s')].usuarioId".formatted(email));
        return ids.getFirst();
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
