package com.pabei.Despensa.infrastructure.integration;

import com.jayway.jsonpath.JsonPath;
import com.pabei.Despensa.domain.model.Producto;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Ver, añadir, marcar, editar y quitar productos de una lista de extremo a extremo (seguridad + controlador + servicio + JPA sobre H2). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProductosIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ProductoRepository productoRepository;

    @Test
    void sinTokenNoSePuedenVerNiAnadirProductos() throws Exception {
        mockMvc.perform(get("/api/grupos/1/listas/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/grupos/1/listas/1/productos")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/grupos/1/listas/1/productos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "Leche"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void losMiembrosVenYAnadenProductosYLosDemasNo() throws Exception {
        String tokenAna = registrar("ana.productos@example.com", "Ana");
        String tokenBea = registrar("bea.productos@example.com", "Bea");
        Integer casa = crearGrupo(tokenAna, "Casa");
        Integer piso = crearGrupo(tokenBea, "Piso");
        Integer compra = crearLista(tokenAna, casa, "Compra semanal");

        anadir(tokenAna, casa, compra, """
                {"nombre": "  Naranjas ", "cantidad": 1.500, "unidad": "KG", "nota": "De zumo"}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Naranjas"))
                .andExpect(jsonPath("$.cantidad").value(1.5))
                .andExpect(jsonPath("$.unidad").value("KG"))
                .andExpect(jsonPath("$.nota").value("De zumo"))
                .andExpect(jsonPath("$.comprado").value(false))
                .andExpect(jsonPath("$.creadoPor.nombre").value("Ana"))
                .andExpect(jsonPath("$.compradoPor").value(nullValue()));
        anadir(tokenAna, casa, compra, """
                {"nombre": "Pan"}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cantidad").value(nullValue()))
                .andExpect(jsonPath("$.unidad").value(nullValue()));

        // Lo que sigue por comprar no se apunta dos veces, sin distinguir mayúsculas.
        anadir(tokenAna, casa, compra, """
                {"nombre": "naranjas"}
                """).andExpect(status().isConflict());

        // Cuando ya se ha comprado, se puede volver a apuntar.
        marcarComprado("Pan", "ana.productos@example.com");
        anadir(tokenAna, casa, compra, """
                {"nombre": "pan", "cantidad": 2}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cantidad").value(2))
                .andExpect(jsonPath("$.unidad").value("UNIDADES"));

        // Primero lo pendiente, por orden de llegada, y al final lo comprado.
        mockMvc.perform(get("/api/grupos/" + casa + "/listas/" + compra + "/productos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAna))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].nombre").value("Naranjas"))
                .andExpect(jsonPath("$[1].nombre").value("pan"))
                .andExpect(jsonPath("$[2].nombre").value("Pan"))
                .andExpect(jsonPath("$[2].comprado").value(true))
                .andExpect(jsonPath("$[2].compradoPor.nombre").value("Ana"));
        mockMvc.perform(get("/api/grupos/" + casa + "/listas/" + compra)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAna))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Compra semanal"))
                .andExpect(jsonPath("$.productosTotales").value(3))
                .andExpect(jsonPath("$.productosPendientes").value(2));

        // Bea no es miembro de Casa: ni ve la lista ni puede añadir, tampoco desde la URL de su grupo.
        mockMvc.perform(get("/api/grupos/" + casa + "/listas/" + compra)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBea))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/grupos/" + casa + "/listas/" + compra + "/productos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBea))
                .andExpect(status().isForbidden());
        anadir(tokenBea, casa, compra, """
                {"nombre": "Intruso"}
                """).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/grupos/" + piso + "/listas/" + compra + "/productos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBea))
                .andExpect(status().isNotFound());
        anadir(tokenBea, piso, compra, """
                {"nombre": "Intruso"}
                """).andExpect(status().isNotFound());
    }

    @Test
    void losMiembrosMarcanEditanYQuitanProductosYLosDemasNo() throws Exception {
        String tokenAna = registrar("ana.gestion@example.com", "Ana");
        String tokenBea = registrar("bea.gestion@example.com", "Bea");
        Integer casa = crearGrupo(tokenAna, "Casa");
        Integer piso = crearGrupo(tokenBea, "Piso");
        Integer compra = crearLista(tokenAna, casa, "Compra semanal");
        Integer otraLista = crearLista(tokenAna, casa, "Barbacoa");
        String productos = "/api/grupos/" + casa + "/listas/" + compra + "/productos";
        Integer leche = idDe(anadir(tokenAna, casa, compra, """
                {"nombre": "Leche", "cantidad": 2, "unidad": "L"}
                """));
        Integer pan = idDe(anadir(tokenAna, casa, compra, """
                {"nombre": "Pan"}
                """));
        Integer huevos = idDe(anadir(tokenAna, casa, compra, """
                {"nombre": "Huevos"}
                """));

        // Marcar guarda quién lo compró; repetirlo no cambia nada.
        conToken(put(productos + "/" + leche + "/comprado"), tokenAna)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.comprado").value(true))
                .andExpect(jsonPath("$.compradoPor.nombre").value("Ana"))
                .andExpect(jsonPath("$.fechaCompra").exists());
        conToken(put(productos + "/" + leche + "/comprado"), tokenAna).andExpect(status().isOk());
        conToken(put(productos + "/" + pan + "/comprado"), tokenAna).andExpect(status().isOk());

        // Lo comprado va al final, empezando por lo último que se compró.
        conToken(get(productos), tokenAna)
                .andExpect(jsonPath("$[0].nombre").value("Huevos"))
                .andExpect(jsonPath("$[1].nombre").value("Pan"))
                .andExpect(jsonPath("$[2].nombre").value("Leche"));

        // Editar: no se puede llamar a algo pendiente como otra cosa que ya está por comprar.
        editar(tokenAna, productos + "/" + huevos, """
                {"nombre": "Huevos camperos", "cantidad": 12, "nota": "De la granja"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Huevos camperos"))
                .andExpect(jsonPath("$.cantidad").value(12))
                .andExpect(jsonPath("$.unidad").value("UNIDADES"))
                .andExpect(jsonPath("$.nota").value("De la granja"));
        anadir(tokenAna, casa, compra, """
                {"nombre": "Leche"}
                """).andExpect(status().isCreated());
        editar(tokenAna, productos + "/" + huevos, """
                {"nombre": "leche"}
                """).andExpect(status().isConflict());

        // Desmarcar la leche comprada chocaría con la que se acaba de volver a apuntar.
        conToken(delete(productos + "/" + leche + "/comprado"), tokenAna).andExpect(status().isConflict());
        conToken(delete(productos + "/" + pan + "/comprado"), tokenAna)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.comprado").value(false))
                .andExpect(jsonPath("$.compradoPor").value(nullValue()));

        // Bea no es del grupo, y un producto solo se encuentra desde su propia lista.
        conToken(put(productos + "/" + pan + "/comprado"), tokenBea).andExpect(status().isForbidden());
        conToken(delete(productos + "/" + pan), tokenBea).andExpect(status().isForbidden());
        conToken(delete(productos + "/comprados"), tokenBea).andExpect(status().isForbidden());
        conToken(put("/api/grupos/" + piso + "/listas/" + compra + "/productos/" + pan + "/comprado"), tokenBea)
                .andExpect(status().isNotFound());
        conToken(delete("/api/grupos/" + casa + "/listas/" + otraLista + "/productos/" + pan), tokenAna)
                .andExpect(status().isNotFound());

        // Quitar uno y vaciar lo comprado (solo queda la leche comprada).
        conToken(delete(productos + "/" + huevos), tokenAna).andExpect(status().isNoContent());
        conToken(delete(productos + "/comprados"), tokenAna).andExpect(status().isNoContent());
        conToken(get(productos), tokenAna)
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].nombre").value("Pan"))
                .andExpect(jsonPath("$[1].nombre").value("Leche"))
                .andExpect(jsonPath("$[1].comprado").value(false));
        conToken(delete(productos + "/" + huevos), tokenAna).andExpect(status().isNotFound());
    }

    private ResultActions conToken(MockHttpServletRequestBuilder peticion, String token) throws Exception {
        return mockMvc.perform(peticion.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions editar(String token, String url, String cuerpo) throws Exception {
        return mockMvc.perform(put(url)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo));
    }

    private Integer idDe(ResultActions creado) throws Exception {
        String cuerpo = creado.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(cuerpo, "$.productoId");
    }

    private void marcarComprado(String nombre, String emailComprador) {
        var comprador = usuarioRepository.findByEmail(emailComprador).orElseThrow();
        Producto producto = productoRepository.findAll().stream()
                .filter(p -> p.getNombre().equals(nombre))
                .findFirst()
                .orElseThrow();
        producto.marcarComprado(comprador);
        productoRepository.saveAndFlush(producto);
        entityManager.clear();
    }

    private ResultActions anadir(String token, Integer grupoId, Integer listaId, String cuerpo) throws Exception {
        return mockMvc.perform(post("/api/grupos/" + grupoId + "/listas/" + listaId + "/productos")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo));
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
