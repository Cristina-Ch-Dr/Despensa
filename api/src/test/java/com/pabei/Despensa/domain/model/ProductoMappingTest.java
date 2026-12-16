package com.pabei.Despensa.domain.model;

import com.pabei.Despensa.domain.repository.ProductoRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Comprueba el mapeo JPA de Grupo → Lista → Producto sobre H2.
 */
@DataJpaTest
class ProductoMappingTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private ProductoRepository productoRepository;

    private Usuario juan;
    private Usuario maria;
    private Lista lista;

    @BeforeEach
    void prepararDatos() {
        juan = usuario("Juan", "juan@email.com");
        maria = usuario("María", "maria@email.com");

        Grupo grupo = new Grupo();
        grupo.setNombre("Casa");
        lista = new Lista();
        lista.setNombre("Compra semanal");
        // Con @Data esto provocaba un StackOverflowError: hashCode de Lista → Grupo → listas → Lista...
        grupo.agregarLista(lista);
        em.persist(grupo);
        em.flush();
    }

    @Test
    void guardaUnProductoConSusDatosYSuCreador() {
        Producto leche = producto("Leche", juan);
        leche.setCantidad(new BigDecimal("1.5"));
        leche.setUnidad(UnidadMedida.L);
        leche.setNota("Sin lactosa");
        em.flush();
        em.clear();

        Producto guardado = em.find(Producto.class, leche.getProductoId());

        assertThat(guardado.getNombre()).isEqualTo("Leche");
        assertThat(guardado.getCantidad()).isEqualByComparingTo("1.5");
        assertThat(guardado.getUnidad()).isEqualTo(UnidadMedida.L);
        assertThat(guardado.getNota()).isEqualTo("Sin lactosa");
        assertThat(guardado.isComprado()).isFalse();
        assertThat(guardado.getCreadoPor().getUsuarioId()).isEqualTo(juan.getUsuarioId());
        assertThat(guardado.getLista().getListaId()).isEqualTo(lista.getListaId());
        assertThat(guardado.getFechaCreacion()).isNotNull();
    }

    @Test
    void marcarYDesmarcarCompradoMantieneLosDatosDeCompraCoherentes() {
        Producto pan = producto("Pan", juan);

        pan.marcarComprado(maria);
        em.flush();
        em.clear();
        Producto comprado = em.find(Producto.class, pan.getProductoId());
        assertThat(comprado.isComprado()).isTrue();
        assertThat(comprado.getCompradoPor().getUsuarioId()).isEqualTo(maria.getUsuarioId());
        assertThat(comprado.getFechaCompra()).isNotNull();

        comprado.desmarcarComprado();
        em.flush();
        em.clear();
        Producto pendiente = em.find(Producto.class, pan.getProductoId());
        assertThat(pendiente.isComprado()).isFalse();
        assertThat(pendiente.getCompradoPor()).isNull();
        assertThat(pendiente.getFechaCompra()).isNull();
    }

    @Test
    void laListaDevuelvePrimeroLosProductosPendientes() {
        Producto leche = producto("Leche", juan);
        producto("Huevos", maria);
        leche.marcarComprado(maria);
        em.flush();
        em.clear();

        Lista recargada = em.find(Lista.class, lista.getListaId());
        List<String> nombres = recargada.getProductos().stream().map(Producto::getNombre).toList();
        List<String> desdeRepositorio = productoRepository
                .findByListaListaIdOrderByCompradoAscFechaCompraDescFechaCreacionAscProductoIdAsc(lista.getListaId())
                .stream().map(Producto::getNombre).toList();

        assertThat(nombres).containsExactly("Huevos", "Leche");
        assertThat(desdeRepositorio).containsExactly("Huevos", "Leche");
    }

    @Test
    void quitarUnProductoDeLaListaLoBorra() {
        Producto pan = producto("Pan", juan);
        em.flush();

        lista.quitarProducto(pan);
        em.flush();

        assertThat(productoRepository.findById(pan.getProductoId())).isEmpty();
    }

    @Test
    void noSePuedeGuardarUnProductoSinNombre() {
        // Con IDENTITY el INSERT se lanza al hacer persist, así que la restricción salta ahí.
        assertThatThrownBy(() -> producto(null, juan))
                .isInstanceOf(ConstraintViolationException.class)
                .hasMessageContaining("NOMBRE");
    }

    private Producto producto(String nombre, Usuario creadoPor) {
        Producto producto = new Producto();
        producto.setNombre(nombre);
        producto.setCreadoPor(creadoPor);
        lista.agregarProducto(producto);
        em.persist(producto);
        return producto;
    }

    private Usuario usuario(String nombre, String email) {
        Usuario usuario = new Usuario();
        usuario.setNombre(nombre);
        usuario.setEmail(email);
        usuario.setPassword("hash");
        return em.persist(usuario);
    }
}
