package com.pabei.Despensa.application.service;

import com.pabei.Despensa.application.services.ProductosService;
import com.pabei.Despensa.domain.dto.ProductoRequest;
import com.pabei.Despensa.domain.dto.ProductoResponse;
import com.pabei.Despensa.domain.exceptions.GrupoNoAutorizadoException;
import com.pabei.Despensa.domain.exceptions.GrupoNoEncontradoException;
import com.pabei.Despensa.domain.exceptions.ListaNoEncontradaException;
import com.pabei.Despensa.domain.exceptions.ProductoConflictoException;
import com.pabei.Despensa.domain.exceptions.ProductoNoEncontradoException;
import com.pabei.Despensa.domain.model.Grupo;
import com.pabei.Despensa.domain.model.Lista;
import com.pabei.Despensa.domain.model.Producto;
import com.pabei.Despensa.domain.model.UnidadMedida;
import com.pabei.Despensa.domain.model.Usuario;
import com.pabei.Despensa.domain.repository.GrupoRepository;
import com.pabei.Despensa.domain.repository.ListaRepository;
import com.pabei.Despensa.domain.repository.ProductoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductosServiceTest {

    @Mock
    private GrupoRepository grupoRepository;

    @Mock
    private ListaRepository listaRepository;

    @Mock
    private ProductoRepository productoRepository;

    @InjectMocks
    private ProductosService productosService;

    private final Usuario ana = usuario(1L, "Ana");
    private final Grupo casa = grupo(10L, ana);
    private final Lista compra = lista(4L, casa);

    @Test
    void anadirGuardaElProductoEnLaListaConSuAutor() {
        prepararListaDeCasa();
        when(productoRepository.save(any(Producto.class))).thenAnswer(invocacion -> {
            Producto producto = invocacion.getArgument(0);
            producto.setProductoId(20L);
            return producto;
        });

        ProductoResponse response = productosService.anadirProducto(10L, 4L, 1L,
                new ProductoRequest("  Leche   entera ", new BigDecimal("2.000"), UnidadMedida.L, "  Sin lactosa "));

        assertEquals(20L, response.getProductoId());
        assertEquals(4L, response.getListaId());
        assertEquals("Leche entera", response.getNombre(), "Se quitan los espacios de más");
        assertEquals("2", response.getCantidad().toPlainString(), "La cantidad sale sin ceros de relleno");
        assertEquals(UnidadMedida.L, response.getUnidad());
        assertEquals("Sin lactosa", response.getNota());
        assertFalse(response.isComprado());
        assertEquals(1L, response.getCreadoPor().getUsuarioId());
        assertNull(response.getCompradoPor());
        assertEquals(1, compra.getProductos().size());
        assertSame(compra, compra.getProductos().get(0).getLista());
    }

    @Test
    void sinCantidadNoSeGuardaUnidadYConCantidadSinUnidadSonUnidades() {
        prepararListaDeCasa();
        when(productoRepository.save(any(Producto.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        ProductoResponse soloNombre = productosService.anadirProducto(10L, 4L, 1L,
                new ProductoRequest("Pan", null, UnidadMedida.KG, "   "));
        ProductoResponse conCantidad = productosService.anadirProducto(10L, 4L, 1L,
                new ProductoRequest("Huevos", new BigDecimal("12"), null, null));

        assertNull(soloNombre.getCantidad());
        assertNull(soloNombre.getUnidad(), "Una unidad sin cantidad no se guarda");
        assertNull(soloNombre.getNota(), "La nota en blanco se guarda como null");
        assertEquals(UnidadMedida.UNIDADES, conCantidad.getUnidad());
    }

    @Test
    void noSePuedeApuntarDosVecesAlgoQueSigueSinComprar() {
        prepararListaDeCasa();
        when(productoRepository.existsByListaListaIdAndCompradoFalseAndNombreIgnoreCase(4L, "Leche"))
                .thenReturn(true);

        ProductoConflictoException error = assertThrows(ProductoConflictoException.class, () ->
                productosService.anadirProducto(10L, 4L, 1L, new ProductoRequest(" Leche ", null, null, null)));
        assertTrue(error.getMessage().contains("Leche"));
        verify(productoRepository, never()).save(any());
    }

    @Test
    void listarDevuelveLosProductosConQuienLosAnadioYQuienLosCompro() {
        prepararListaDeCasa();
        Producto leche = producto(1L, "Leche");
        Producto pan = producto(2L, "Pan");
        pan.marcarComprado(ana);
        when(productoRepository.findByListaListaIdOrderByCompradoAscFechaCompraDescFechaCreacionAscProductoIdAsc(4L)).thenReturn(List.of(leche, pan));

        List<ProductoResponse> productos = productosService.listarProductos(10L, 4L, 1L);

        assertEquals(List.of("Leche", "Pan"), productos.stream().map(ProductoResponse::getNombre).toList());
        assertFalse(productos.get(0).isComprado());
        assertTrue(productos.get(1).isComprado());
        assertEquals("Ana", productos.get(1).getCompradoPor().getNombre());
        assertEquals("Ana", productos.get(0).getCreadoPor().getNombre());
    }

    @Test
    void quienNoEsMiembroNoVeNiAnadeProductos() {
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));

        assertThrows(GrupoNoAutorizadoException.class, () -> productosService.listarProductos(10L, 4L, 2L));
        assertThrows(GrupoNoAutorizadoException.class, () ->
                productosService.anadirProducto(10L, 4L, 2L, new ProductoRequest("Leche", null, null, null)));
        verifyNoInteractions(listaRepository, productoRepository);
    }

    @Test
    void unaListaDeOtroGrupoDa404YUnGrupoInexistenteTambien() {
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));
        when(grupoRepository.findById(99L)).thenReturn(Optional.empty());
        when(listaRepository.findByListaIdAndGrupoGrupoId(7L, 10L)).thenReturn(Optional.empty());

        assertThrows(ListaNoEncontradaException.class, () -> productosService.listarProductos(10L, 7L, 1L));
        assertThrows(ListaNoEncontradaException.class, () ->
                productosService.anadirProducto(10L, 7L, 1L, new ProductoRequest("Leche", null, null, null)));
        assertThrows(GrupoNoEncontradoException.class, () -> productosService.listarProductos(99L, 4L, 1L));
        verifyNoInteractions(productoRepository);
    }

    @Test
    void editarCambiaLosDatosConLasMismasReglasQueAlAnadir() {
        prepararListaDeCasa();
        Producto leche = producto(1L, "Leche");
        leche.setCantidad(new BigDecimal("2"));
        leche.setUnidad(UnidadMedida.L);
        leche.setNota("Entera");
        when(productoRepository.findByProductoIdAndListaListaId(1L, 4L)).thenReturn(Optional.of(leche));

        ProductoResponse response = productosService.editarProducto(10L, 4L, 1L, 1L,
                new ProductoRequest("  Leche   sin lactosa ", null, UnidadMedida.KG, "  "));

        assertEquals("Leche sin lactosa", response.getNombre());
        assertNull(response.getCantidad());
        assertNull(response.getUnidad(), "Sin cantidad no se guarda unidad");
        assertNull(response.getNota(), "Una nota en blanco borra la que había");
        assertEquals("Ana", response.getCreadoPor().getNombre(), "Editar no cambia quién lo añadió");
        verify(productoRepository).existsByListaListaIdAndCompradoFalseAndNombreIgnoreCaseAndProductoIdNot(
                4L, "Leche sin lactosa", 1L);
    }

    @Test
    void editarNoDejaPonerElNombreDeOtroPendientePeroLoCompradoSi() {
        prepararListaDeCasa();
        Producto leche = producto(1L, "Leche");
        Producto pan = producto(2L, "Pan");
        pan.marcarComprado(ana);
        when(productoRepository.findByProductoIdAndListaListaId(1L, 4L)).thenReturn(Optional.of(leche));
        when(productoRepository.findByProductoIdAndListaListaId(2L, 4L)).thenReturn(Optional.of(pan));
        when(productoRepository.existsByListaListaIdAndCompradoFalseAndNombreIgnoreCaseAndProductoIdNot(
                4L, "Huevos", 1L)).thenReturn(true);

        assertThrows(ProductoConflictoException.class, () -> productosService.editarProducto(10L, 4L, 1L, 1L,
                new ProductoRequest("Huevos", null, null, null)));
        assertEquals("Leche", leche.getNombre(), "Si choca, no se cambia nada");

        ProductoResponse comprado = productosService.editarProducto(10L, 4L, 2L, 1L,
                new ProductoRequest("Huevos", null, null, null));
        assertEquals("Huevos", comprado.getNombre());
        assertTrue(comprado.isComprado());
    }

    @Test
    void marcarGuardaQuienLoComproYRepetirloNoLoCambia() {
        Usuario bea = usuario(2L, "Bea");
        casa.agregarMiembro(bea);
        prepararListaDeCasa();
        Producto leche = producto(1L, "Leche");
        when(productoRepository.findByProductoIdAndListaListaId(1L, 4L)).thenReturn(Optional.of(leche));

        ProductoResponse marcado = productosService.marcarComprado(10L, 4L, 1L, 1L);
        ProductoResponse otraVez = productosService.marcarComprado(10L, 4L, 1L, 2L);

        assertTrue(marcado.isComprado());
        assertEquals("Ana", marcado.getCompradoPor().getNombre());
        assertEquals("Ana", otraVez.getCompradoPor().getNombre(), "Quien lo compró primero se mantiene");
        assertEquals(marcado.getFechaCompra(), otraVez.getFechaCompra());
    }

    @Test
    void desmarcarLoDevuelveAPendienteSalvoQueSeHayaVueltoAApuntar() {
        prepararListaDeCasa();
        Producto leche = producto(1L, "Leche");
        Producto pan = producto(2L, "Pan");
        leche.marcarComprado(ana);
        pan.marcarComprado(ana);
        when(productoRepository.findByProductoIdAndListaListaId(1L, 4L)).thenReturn(Optional.of(leche));
        when(productoRepository.findByProductoIdAndListaListaId(2L, 4L)).thenReturn(Optional.of(pan));
        when(productoRepository.existsByListaListaIdAndCompradoFalseAndNombreIgnoreCaseAndProductoIdNot(
                4L, "Leche", 1L)).thenReturn(false);
        when(productoRepository.existsByListaListaIdAndCompradoFalseAndNombreIgnoreCaseAndProductoIdNot(
                4L, "Pan", 2L)).thenReturn(true);

        ProductoResponse response = productosService.desmarcarComprado(10L, 4L, 1L, 1L);
        assertFalse(response.isComprado());
        assertNull(response.getCompradoPor());
        assertNull(response.getFechaCompra());

        ProductoConflictoException error = assertThrows(ProductoConflictoException.class,
                () -> productosService.desmarcarComprado(10L, 4L, 2L, 1L));
        assertTrue(error.getMessage().contains("Pan"));
        assertTrue(pan.isComprado(), "Si choca, sigue comprado");
    }

    @Test
    void quitarBorraElProductoYVaciarCompradosBorraSoloLoComprado() {
        prepararListaDeCasa();
        Producto leche = producto(1L, "Leche");
        compra.agregarProducto(leche);
        when(productoRepository.findByProductoIdAndListaListaId(1L, 4L)).thenReturn(Optional.of(leche));

        productosService.quitarProducto(10L, 4L, 1L, 1L);
        productosService.vaciarComprados(10L, 4L, 1L);

        assertTrue(compra.getProductos().isEmpty(), "Al quitarlo de la lista, JPA lo borra (orphanRemoval)");
        assertNull(leche.getLista());
        verify(productoRepository).borrarComprados(4L);
    }

    @Test
    void unProductoDeOtraListaDa404() {
        prepararListaDeCasa();
        when(productoRepository.findByProductoIdAndListaListaId(8L, 4L)).thenReturn(Optional.empty());

        assertThrows(ProductoNoEncontradoException.class, () -> productosService.marcarComprado(10L, 4L, 8L, 1L));
        assertThrows(ProductoNoEncontradoException.class, () -> productosService.desmarcarComprado(10L, 4L, 8L, 1L));
        assertThrows(ProductoNoEncontradoException.class, () -> productosService.quitarProducto(10L, 4L, 8L, 1L));
        assertThrows(ProductoNoEncontradoException.class, () -> productosService.editarProducto(10L, 4L, 8L, 1L,
                new ProductoRequest("Leche", null, null, null)));
        assertTrue(compra.getProductos().isEmpty());
    }

    @Test
    void quienNoEsMiembroNoGestionaProductos() {
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));

        assertThrows(GrupoNoAutorizadoException.class, () -> productosService.marcarComprado(10L, 4L, 1L, 2L));
        assertThrows(GrupoNoAutorizadoException.class, () -> productosService.desmarcarComprado(10L, 4L, 1L, 2L));
        assertThrows(GrupoNoAutorizadoException.class, () -> productosService.quitarProducto(10L, 4L, 1L, 2L));
        assertThrows(GrupoNoAutorizadoException.class, () -> productosService.vaciarComprados(10L, 4L, 2L));
        assertThrows(GrupoNoAutorizadoException.class, () -> productosService.editarProducto(10L, 4L, 1L, 2L,
                new ProductoRequest("Leche", null, null, null)));
        verifyNoInteractions(listaRepository, productoRepository);
    }

    private void prepararListaDeCasa() {
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));
        when(listaRepository.findByListaIdAndGrupoGrupoId(4L, 10L)).thenReturn(Optional.of(compra));
    }

    private Producto producto(Long id, String nombre) {
        Producto producto = new Producto();
        producto.setProductoId(id);
        producto.setNombre(nombre);
        producto.setCreadoPor(ana);
        producto.setLista(compra);
        return producto;
    }

    private Lista lista(Long id, Grupo grupo) {
        Lista lista = new Lista();
        lista.setListaId(id);
        lista.setNombre("Compra semanal");
        lista.setGrupo(grupo);
        return lista;
    }

    private Grupo grupo(Long id, Usuario miembro) {
        Grupo grupo = new Grupo();
        grupo.setGrupoId(id);
        grupo.setNombre("Casa");
        grupo.agregarMiembro(miembro);
        return grupo;
    }

    private Usuario usuario(Long id, String nombre) {
        Usuario usuario = new Usuario();
        usuario.setUsuarioId(id);
        usuario.setNombre(nombre);
        usuario.setApellidos("Prueba");
        usuario.setEmail(nombre.toLowerCase() + "@example.com");
        return usuario;
    }
}
