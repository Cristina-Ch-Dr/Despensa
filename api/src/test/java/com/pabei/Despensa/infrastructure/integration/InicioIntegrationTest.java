package com.pabei.Despensa.infrastructure.integration;

import com.jayway.jsonpath.JsonPath;
import com.pabei.Despensa.domain.model.Grupo;
import com.pabei.Despensa.domain.model.Usuario;
import com.pabei.Despensa.domain.repository.GrupoRepository;
import com.pabei.Despensa.domain.repository.ListaAncladaRepository;
import com.pabei.Despensa.domain.repository.ListaRepository;
import com.pabei.Despensa.domain.repository.UsuarioRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Inicio y anclaje de listas de extremo a extremo (seguridad + controlador + servicio + JPA sobre H2). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class InicioIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private GrupoRepository grupoRepository;

    @Autowired
    private ListaRepository listaRepository;

    @Autowired
    private ListaAncladaRepository listaAncladaRepository;

    @Test
    void sinTokenNoHayInicioNiAnclajes() throws Exception {
        mockMvc.perform(get("/api/inicio/listas")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/grupos/1/listas/1/anclaje")).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/grupos/1/listas/1/anclaje")).andExpect(status().isUnauthorized());
    }

    @Test
    void elInicioEnsenaPrimeroLoAncladoYElAnclajeEsDeCadaUsuario() throws Exception {
        String tokenAna = registrar("ana.inicio@example.com");
        String tokenBea = registrar("bea.inicio@example.com");
        Integer casa = crearGrupo(tokenAna, "Casa");
        Integer piso = crearGrupo(tokenAna, "Piso");
        Integer compra = crearLista(tokenAna, casa, "Compra semanal");
        Integer limpieza = crearLista(tokenAna, casa, "Limpieza");
        Integer barbacoa = crearLista(tokenAna, piso, "Barbacoa");
        for (String producto : new String[]{"Leche", "Pan", "Huevos", "Tomates", "Café"}) {
            anadirProducto(tokenAna, casa, compra, producto);
        }
        // Bea entra en Casa (sin pasar por invitaciones, que tienen sus propios tests).
        unirAlGrupo("bea.inicio@example.com", casa);

        // Sin anclar nada, salen todas por actividad: la compra semanal es la última en la que se apuntó algo.
        inicio(tokenAna)
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].nombre").value("Compra semanal"))
                .andExpect(jsonPath("$[0].nombreGrupo").value("Casa"))
                .andExpect(jsonPath("$[0].productosPendientes").value(5))
                .andExpect(jsonPath("$[0].vistaPrevia", hasSize(4)))
                .andExpect(jsonPath("$[0].vistaPrevia[0].nombre").value("Leche"))
                .andExpect(jsonPath("$[0].anclada").value(false));

        // Ana ancla la barbacoa y la limpieza; anclar dos veces no duplica nada.
        anclar(tokenAna, piso, barbacoa).andExpect(status().isNoContent());
        anclar(tokenAna, casa, limpieza).andExpect(status().isNoContent());
        anclar(tokenAna, casa, limpieza).andExpect(status().isNoContent());
        inicio(tokenAna)
                .andExpect(jsonPath("$[0].nombre").value("Limpieza"))
                .andExpect(jsonPath("$[0].anclada").value(true))
                .andExpect(jsonPath("$[1].nombre").value("Barbacoa"))
                .andExpect(jsonPath("$[2].nombre").value("Compra semanal"))
                .andExpect(jsonPath("$[2].anclada").value(false));
        mockMvc.perform(get("/api/grupos/" + casa + "/listas").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAna))
                .andExpect(jsonPath("$[?(@.nombre == 'Limpieza')].anclada").value(true));

        // A Bea no le cambia nada lo que ancle Ana, y no ve ni puede anclar las listas de Piso.
        inicio(tokenBea)
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].nombre").value("Compra semanal"))
                .andExpect(jsonPath("$[1].anclada").value(false));
        anclar(tokenBea, piso, barbacoa).andExpect(status().isForbidden());
        anclar(tokenBea, casa, barbacoa).andExpect(status().isNotFound());

        // Desanclar la deja otra vez entre las recientes.
        mockMvc.perform(delete("/api/grupos/" + casa + "/listas/" + limpieza + "/anclaje")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAna))
                .andExpect(status().isNoContent());
        inicio(tokenAna)
                .andExpect(jsonPath("$[0].nombre").value("Barbacoa"))
                .andExpect(jsonPath("$[1].anclada").value(false));
    }

    @Test
    void borrarUnaListaOSalirDelGrupoQuitaSusAnclajes() throws Exception {
        String tokenAna = registrar("ana.anclajes@example.com");
        String tokenBea = registrar("bea.anclajes@example.com");
        Integer casa = crearGrupo(tokenAna, "Casa");
        Integer compra = crearLista(tokenAna, casa, "Compra semanal");
        Integer limpieza = crearLista(tokenAna, casa, "Limpieza");
        unirAlGrupo("bea.anclajes@example.com", casa);
        anclar(tokenAna, casa, compra).andExpect(status().isNoContent());
        anclar(tokenBea, casa, compra).andExpect(status().isNoContent());
        anclar(tokenBea, casa, limpieza).andExpect(status().isNoContent());

        // Borrar una lista anclada por los dos se lleva los dos anclajes.
        mockMvc.perform(delete("/api/grupos/" + casa + "/listas/" + compra)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAna))
                .andExpect(status().isNoContent());
        entityManager.flush();
        entityManager.clear();
        assertFalse(listaRepository.existsById(compra.longValue()));
        assertEquals(1, listaAncladaRepository.count());

        // Si Bea sale, pierde su anclaje; el grupo y sus listas siguen para Ana.
        salir(tokenBea, casa);
        assertEquals(0, listaAncladaRepository.count());
        inicio(tokenBea).andExpect(jsonPath("$", hasSize(0)));

        // Si sale la última persona, el grupo se borra aunque tenga listas ancladas.
        anclar(tokenAna, casa, limpieza).andExpect(status().isNoContent());
        salir(tokenAna, casa);
        assertFalse(grupoRepository.existsById(casa.longValue()));
        assertEquals(0, listaAncladaRepository.count());
    }

    private ResultActions inicio(String token) throws Exception {
        return mockMvc.perform(get("/api/inicio/listas").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
    }

    /** Como cada petición real va en su propia transacción, se vacía el contexto de persistencia al acabar. */
    private ResultActions anclar(String token, Integer grupoId, Integer listaId) throws Exception {
        ResultActions resultado = mockMvc.perform(put("/api/grupos/" + grupoId + "/listas/" + listaId + "/anclaje")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
        entityManager.flush();
        entityManager.clear();
        return resultado;
    }

    private void salir(String token, Integer grupoId) throws Exception {
        mockMvc.perform(post("/api/grupos/" + grupoId + "/salir").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().is2xxSuccessful());
        entityManager.flush();
        entityManager.clear();
    }

    private void unirAlGrupo(String email, Integer grupoId) {
        Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow();
        Grupo grupo = grupoRepository.findById(grupoId.longValue()).orElseThrow();
        grupo.agregarMiembro(usuario);
        entityManager.flush();
        entityManager.clear();
    }

    private void anadirProducto(String token, Integer grupoId, Integer listaId, String nombre) throws Exception {
        mockMvc.perform(post("/api/grupos/" + grupoId + "/listas/" + listaId + "/productos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "%s"}
                                """.formatted(nombre)))
                .andExpect(status().isCreated());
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
