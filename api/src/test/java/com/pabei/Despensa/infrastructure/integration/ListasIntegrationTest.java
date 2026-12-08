package com.pabei.Despensa.infrastructure.integration;

import com.jayway.jsonpath.JsonPath;
import com.pabei.Despensa.domain.model.Lista;
import com.pabei.Despensa.domain.model.Producto;
import com.pabei.Despensa.domain.repository.ListaRepository;
import com.pabei.Despensa.domain.repository.ProductoRepository;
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

import java.time.LocalDate;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Listas de un grupo de extremo a extremo (seguridad + controlador + servicio + JPA sobre H2). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ListasIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ListaRepository listaRepository;

    @Autowired
    private ProductoRepository productoRepository;

    @Test
    void sinTokenNoSePuedenVerNiGestionarListas() throws Exception {
        mockMvc.perform(get("/api/grupos/1/listas")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/grupos/1/listas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "Compra"}
                                """))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/grupos/1/listas/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void losMiembrosCreanEditanYBorranListasYLosDemasNoLasVen() throws Exception {
        String tokenAna = registrar("ana.listas@example.com");
        String tokenBea = registrar("bea.listas@example.com");
        Integer grupoAna = crearGrupo(tokenAna, "Casa");
        Integer grupoBea = crearGrupo(tokenBea, "Piso");

        Integer compra = crearLista(tokenAna, grupoAna, """
                {"nombre": "  Compra semanal ", "descripcion": "Lo de siempre"}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Compra semanal"))
                .andExpect(jsonPath("$.tipo").value("COMPRA"))
                .andExpect(jsonPath("$.fechaEvento").value(nullValue()))
                .andExpect(jsonPath("$.productosTotales").value(0))
                .andReturn().getResponse().getContentAsString().transform(json -> JsonPath.read(json, "$.listaId"));
        String fecha = LocalDate.now().plusDays(7).toString();
        Integer barbacoa = crearLista(tokenAna, grupoAna, """
                {"nombre": "Barbacoa", "tipo": "EVENTO", "fechaEvento": "%s"}
                """.formatted(fecha))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fechaEvento").value(fecha))
                .andReturn().getResponse().getContentAsString().transform(json -> JsonPath.read(json, "$.listaId"));

        // El nombre no se repite dentro del grupo, sin distinguir mayúsculas, pero sí en otro grupo.
        crearLista(tokenAna, grupoAna, """
                {"nombre": "compra SEMANAL"}
                """).andExpect(status().isConflict());
        crearLista(tokenBea, grupoBea, """
                {"nombre": "Compra semanal"}
                """).andExpect(status().isCreated());

        // Bea no es miembro de Casa: no ve sus listas ni puede tocarlas, ni siquiera desde la URL de su grupo.
        mockMvc.perform(get("/api/grupos/" + grupoAna + "/listas").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBea))
                .andExpect(status().isForbidden());
        crearLista(tokenBea, grupoAna, """
                {"nombre": "Intrusa"}
                """).andExpect(status().isForbidden());
        editar(tokenBea, grupoBea, compra, """
                {"nombre": "Mía"}
                """).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/grupos/" + grupoBea + "/listas/" + compra)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBea))
                .andExpect(status().isNotFound());

        // Un producto pendiente y otro comprado en la compra semanal.
        anadirProductos(compra.longValue(), "ana.listas@example.com");

        // El próximo evento sale primero y cada lista trae su recuento de productos.
        mockMvc.perform(get("/api/grupos/" + grupoAna + "/listas").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAna))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].listaId").value(barbacoa))
                .andExpect(jsonPath("$[1].listaId").value(compra))
                .andExpect(jsonPath("$[1].productosTotales").value(2))
                .andExpect(jsonPath("$[1].productosPendientes").value(1));
        mockMvc.perform(get("/api/grupos/" + grupoAna).header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAna))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Casa"))
                .andExpect(jsonPath("$.numeroListas").value(2));
        mockMvc.perform(get("/api/grupos/" + grupoAna).header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBea))
                .andExpect(status().isForbidden());

        // Al dejar de ser evento pierde la fecha; no se le puede poner el nombre de otra lista del grupo.
        editar(tokenAna, grupoAna, barbacoa, """
                {"nombre": "Compra del finde", "tipo": "COMPRA", "fechaEvento": "%s"}
                """.formatted(fecha))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("COMPRA"))
                .andExpect(jsonPath("$.fechaEvento").value(nullValue()));
        editar(tokenAna, grupoAna, barbacoa, """
                {"nombre": "Compra Semanal"}
                """).andExpect(status().isConflict());

        // Borrar la lista se lleva sus productos.
        mockMvc.perform(delete("/api/grupos/" + grupoAna + "/listas/" + compra)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAna))
                .andExpect(status().isNoContent());
        entityManager.flush();
        entityManager.clear();
        assertFalse(listaRepository.existsById(compra.longValue()));
        assertFalse(productoRepository.findAll().stream()
                .anyMatch(producto -> producto.getLista().getListaId().equals(compra.longValue())));
        mockMvc.perform(get("/api/grupos/" + grupoAna + "/listas").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAna))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].nombre").value("Compra del finde"));
    }

    private void anadirProductos(Long listaId, String emailCreador) {
        Lista lista = listaRepository.findById(listaId).orElseThrow();
        var creador = usuarioRepository.findByEmail(emailCreador).orElseThrow();
        Producto leche = new Producto();
        leche.setNombre("Leche");
        leche.setCreadoPor(creador);
        lista.agregarProducto(leche);
        Producto pan = new Producto();
        pan.setNombre("Pan");
        pan.setCreadoPor(creador);
        pan.marcarComprado(creador);
        lista.agregarProducto(pan);
        productoRepository.saveAndFlush(leche);
        productoRepository.saveAndFlush(pan);
        entityManager.clear();
    }

    private ResultActions crearLista(String token, Integer grupoId, String cuerpo) throws Exception {
        return mockMvc.perform(post("/api/grupos/" + grupoId + "/listas")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo));
    }

    private ResultActions editar(String token, Integer grupoId, Integer listaId, String cuerpo) throws Exception {
        return mockMvc.perform(put("/api/grupos/" + grupoId + "/listas/" + listaId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo));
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
