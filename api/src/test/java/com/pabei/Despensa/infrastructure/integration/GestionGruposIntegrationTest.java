package com.pabei.Despensa.infrastructure.integration;

import com.jayway.jsonpath.JsonPath;
import com.pabei.Despensa.domain.model.Grupo;
import com.pabei.Despensa.domain.model.Lista;
import com.pabei.Despensa.domain.model.Producto;
import com.pabei.Despensa.domain.repository.GrupoRepository;
import com.pabei.Despensa.domain.repository.InvitacionGrupoRepository;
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

import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Editar un grupo, cancelar invitaciones y salir del grupo de extremo a extremo
 * (seguridad + controlador + servicio + JPA sobre H2).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class GestionGruposIntegrationTest {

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
    private ProductoRepository productoRepository;

    @Autowired
    private InvitacionGrupoRepository invitacionGrupoRepository;

    @Test
    void sinTokenNoSePuedeEditarNiSalirNiCancelar() throws Exception {
        mockMvc.perform(put("/api/grupos/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "Piso"}
                                """))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/grupos/1/salir")).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/grupos/invitaciones/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void cualquierMiembroEditaElGrupoYCancelaInvitacionesYQuienSaleDejaDeVerlo() throws Exception {
        String tokenAna = registrar("ana.gestion@example.com");
        String tokenBea = registrar("bea.gestion@example.com");
        String tokenCarla = registrar("carla.gestion@example.com");
        hacerAmigos(tokenAna, tokenBea, "bea.gestion@example.com");
        hacerAmigos(tokenAna, tokenCarla, "carla.gestion@example.com");
        Integer beaId = usuarioId(tokenAna, "bea.gestion@example.com");
        Integer carlaId = usuarioId(tokenAna, "carla.gestion@example.com");
        Integer grupoId = crearGrupo(tokenAna, "Casa");
        crearGrupo(tokenAna, "Pueblo");

        // Bea entra al grupo.
        Integer invitacionBea = invitar(tokenAna, grupoId, beaId);
        mockMvc.perform(post("/api/grupos/invitaciones/" + invitacionBea + "/aceptar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBea))
                .andExpect(status().isOk());

        // Carla aún no es miembro: no puede editarlo ni salir.
        editar(tokenCarla, grupoId, "Mío").andExpect(status().isForbidden());
        mockMvc.perform(post("/api/grupos/" + grupoId + "/salir")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenCarla))
                .andExpect(status().isForbidden());

        // Bea, sin haber creado el grupo, lo edita. Ana no puede ponerle el nombre de otro de sus grupos.
        editar(tokenBea, grupoId, "  Piso de Madrid ")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Piso de Madrid"))
                .andExpect(jsonPath("$.miembros", hasSize(2)));
        editar(tokenAna, grupoId, "pueblo").andExpect(status().isConflict());
        editar(tokenAna, grupoId, "").andExpect(status().isBadRequest());

        // Ana invita a Carla y Bea cancela la invitación: Carla deja de verla y se la puede volver a invitar.
        Integer invitacionCarla = invitar(tokenAna, grupoId, carlaId);
        cancelar(tokenCarla, invitacionCarla).andExpect(status().isForbidden());
        cancelar(tokenBea, invitacionCarla).andExpect(status().isNoContent());
        cancelar(tokenBea, invitacionCarla).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/grupos/invitaciones").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenCarla))
                .andExpect(jsonPath("$", hasSize(0)));
        invitar(tokenAna, grupoId, carlaId);

        // Una invitación ya respondida no se cancela.
        cancelar(tokenAna, invitacionBea).andExpect(status().isConflict());

        // Bea sale: deja de ver el grupo y Ana sigue en él.
        mockMvc.perform(post("/api/grupos/" + grupoId + "/salir")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBea))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/grupos").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBea))
                .andExpect(jsonPath("$", hasSize(0)));
        // Los grupos llegan del más reciente al más antiguo: "Pueblo" primero y después el editado.
        mockMvc.perform(get("/api/grupos").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAna))
                .andExpect(jsonPath("$[1].grupoId").value(grupoId))
                .andExpect(jsonPath("$[1].miembros", hasSize(1)))
                .andExpect(jsonPath("$[1].miembros[0].email").value("ana.gestion@example.com"));
        editar(tokenBea, grupoId, "Otra vez").andExpect(status().isForbidden());
    }

    @Test
    void siSaleElUltimoMiembroSeBorraElGrupoConSusListasProductosEInvitaciones() throws Exception {
        String tokenAna = registrar("ana.ultima@example.com");
        String tokenBea = registrar("bea.ultima@example.com");
        hacerAmigos(tokenAna, tokenBea, "bea.ultima@example.com");
        Integer beaId = usuarioId(tokenAna, "bea.ultima@example.com");
        Long grupoId = crearGrupo(tokenAna, "Viaje").longValue();
        invitar(tokenAna, grupoId.intValue(), beaId);

        // Todavía no hay endpoints de productos: la lista y su producto se crean con los repositorios.
        Grupo grupo = grupoRepository.findById(grupoId).orElseThrow();
        Lista lista = new Lista();
        lista.setNombre("Barbacoa");
        grupo.agregarLista(lista);
        listaRepository.saveAndFlush(lista);
        Producto producto = new Producto();
        producto.setNombre("Carbón");
        producto.setCreadoPor(usuarioRepository.findByEmail("ana.ultima@example.com").orElseThrow());
        lista.agregarProducto(producto);
        productoRepository.saveAndFlush(producto);
        Long listaId = lista.getListaId();
        Long productoId = producto.getProductoId();
        entityManager.clear();

        mockMvc.perform(post("/api/grupos/" + grupoId + "/salir")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAna))
                .andExpect(status().isNoContent());
        // Fuerza las sentencias SQL para comprobar que el borrado respeta las claves ajenas.
        entityManager.flush();
        entityManager.clear();

        assertFalse(grupoRepository.existsById(grupoId));
        assertFalse(listaRepository.existsById(listaId));
        assertFalse(productoRepository.existsById(productoId));
        assertTrue(invitacionGrupoRepository.findAll().stream()
                .noneMatch(invitacion -> invitacion.getGrupo().getGrupoId().equals(grupoId)));
        assertEquals(0, usuarioRepository.findByEmail("ana.ultima@example.com").orElseThrow().getGrupos().size());
        mockMvc.perform(get("/api/grupos/invitaciones").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBea))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    private ResultActions editar(String token, Integer grupoId, String nombre) throws Exception {
        return mockMvc.perform(put("/api/grupos/" + grupoId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nombre": "%s"}
                        """.formatted(nombre)));
    }

    private ResultActions cancelar(String token, Integer invitacionId) throws Exception {
        return mockMvc.perform(delete("/api/grupos/invitaciones/" + invitacionId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private Integer invitar(String token, Integer grupoId, Integer amigoId) throws Exception {
        String enviada = mockMvc.perform(post("/api/grupos/" + grupoId + "/invitaciones")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amigosIds": [%d]}
                                """.formatted(amigoId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(enviada, "$[0].invitacionId");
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
