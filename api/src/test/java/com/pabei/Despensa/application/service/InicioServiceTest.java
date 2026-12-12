package com.pabei.Despensa.application.service;

import com.pabei.Despensa.application.services.InicioService;
import com.pabei.Despensa.domain.dto.ListaInicioResponse;
import com.pabei.Despensa.domain.dto.ProductoVistaPreviaResponse;
import com.pabei.Despensa.domain.model.Grupo;
import com.pabei.Despensa.domain.model.Lista;
import com.pabei.Despensa.domain.model.Producto;
import com.pabei.Despensa.domain.ports.InicioPort;
import com.pabei.Despensa.domain.repository.ListaAncladaRepository;
import com.pabei.Despensa.domain.repository.ListaAncladaRepository.Anclaje;
import com.pabei.Despensa.domain.repository.ListaRepository;
import com.pabei.Despensa.domain.repository.ProductoRepository;
import com.pabei.Despensa.domain.repository.ProductoRepository.ActividadLista;
import com.pabei.Despensa.domain.repository.ProductoRepository.RecuentoProductos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InicioServiceTest {

    private static final LocalDateTime HACE_UN_MES = LocalDateTime.of(2026, 11, 1, 10, 0);

    @Mock
    private ListaRepository listaRepository;

    @Mock
    private ListaAncladaRepository listaAncladaRepository;

    @Mock
    private ProductoRepository productoRepository;

    @InjectMocks
    private InicioService inicioService;

    private final Grupo casa = grupo(10L, "Casa");
    private final Grupo piso = grupo(20L, "Piso");

    @Test
    void sinGruposNiListasNoConsultaNadaMas() {
        when(listaRepository.findListasDelUsuario(1L)).thenReturn(List.of());

        assertTrue(inicioService.listasDelInicio(1L).isEmpty());
        verifyNoInteractions(listaAncladaRepository, productoRepository);
    }

    @Test
    void primeroLasAncladasDeLaUltimaALaPrimeraYDespuesLasDeActividadMasReciente() {
        Lista compra = lista(1L, "Compra semanal", casa, HACE_UN_MES);
        Lista limpieza = lista(2L, "Limpieza", casa, HACE_UN_MES.plusDays(1));
        Lista barbacoa = lista(3L, "Barbacoa", piso, HACE_UN_MES.plusDays(2));
        Lista desayuno = lista(4L, "Desayuno", piso, HACE_UN_MES.plusDays(3));
        when(listaRepository.findListasDelUsuario(1L)).thenReturn(List.of(compra, limpieza, barbacoa, desayuno));
        when(listaAncladaRepository.anclajesDelUsuario(1L)).thenReturn(List.of(
                anclaje(2L, HACE_UN_MES.plusDays(10)),
                anclaje(3L, HACE_UN_MES.plusDays(20)),
                anclaje(99L, HACE_UN_MES.plusDays(30))));
        // A la compra semanal se le acaba de apuntar algo: pasa por delante del desayuno, creado después.
        when(productoRepository.actividadPorLista(anyCollection())).thenReturn(List.of(
                actividad(1L, HACE_UN_MES.plusDays(15), null)));

        List<ListaInicioResponse> listas = inicioService.listasDelInicio(1L);

        assertEquals(List.of("Barbacoa", "Limpieza", "Compra semanal", "Desayuno"),
                listas.stream().map(ListaInicioResponse::getNombre).toList());
        assertTrue(listas.get(0).isAnclada());
        assertTrue(listas.get(1).isAnclada());
        assertFalse(listas.get(2).isAnclada());
        assertEquals("Piso", listas.get(0).getNombreGrupo());
        assertEquals(20L, listas.get(0).getGrupoId());
    }

    @Test
    void comprarAlgoTambienCuentaComoActividad() {
        Lista compra = lista(1L, "Compra semanal", casa, HACE_UN_MES);
        Lista desayuno = lista(2L, "Desayuno", casa, HACE_UN_MES.plusDays(3));
        when(listaRepository.findListasDelUsuario(1L)).thenReturn(List.of(compra, desayuno));
        when(productoRepository.actividadPorLista(anyCollection())).thenReturn(List.of(
                actividad(1L, HACE_UN_MES, HACE_UN_MES.plusDays(5))));

        List<ListaInicioResponse> listas = inicioService.listasDelInicio(1L);

        assertEquals(List.of("Compra semanal", "Desayuno"), listas.stream().map(ListaInicioResponse::getNombre).toList());
    }

    @Test
    void lasRecientesSinAnclarTienenUnMaximoPeroLasAncladasSalenTodas() {
        List<Lista> listas = new ArrayList<>();
        IntStream.rangeClosed(1, 10).forEach(i -> listas.add(lista((long) i, "Lista " + i, casa, HACE_UN_MES.plusDays(i))));
        when(listaRepository.findListasDelUsuario(1L)).thenReturn(listas);
        when(listaAncladaRepository.anclajesDelUsuario(1L)).thenReturn(List.of(
                anclaje(1L, HACE_UN_MES), anclaje(2L, HACE_UN_MES.plusHours(1))));

        List<ListaInicioResponse> inicio = inicioService.listasDelInicio(1L);

        assertEquals(2 + InicioPort.MAX_RECIENTES, inicio.size());
        assertEquals(List.of("Lista 2", "Lista 1", "Lista 10", "Lista 9", "Lista 8", "Lista 7", "Lista 6", "Lista 5"),
                inicio.stream().map(ListaInicioResponse::getNombre).toList());
    }

    @Test
    void cadaListaTraeSuRecuentoYUnaVistaPreviaDeSusPrimerosPendientes() {
        Lista compra = lista(1L, "Compra semanal", casa, HACE_UN_MES);
        Lista vacia = lista(2L, "Vacía", casa, HACE_UN_MES);
        when(listaRepository.findListasDelUsuario(1L)).thenReturn(List.of(compra, vacia));
        when(productoRepository.contarPorLista(anyCollection())).thenReturn(List.of(recuento(1L, 7, 5)));
        when(productoRepository.pendientesDeListas(anyCollection())).thenReturn(List.of(
                producto(11L, "Leche", compra), producto(12L, "Pan", compra), producto(13L, "Huevos", compra),
                producto(14L, "Tomates", compra), producto(15L, "Café", compra)));

        List<ListaInicioResponse> listas = inicioService.listasDelInicio(1L);

        ListaInicioResponse primera = listas.stream().filter(l -> l.getListaId() == 1L).findFirst().orElseThrow();
        assertEquals(7, primera.getProductosTotales());
        assertEquals(5, primera.getProductosPendientes());
        assertEquals(List.of("Leche", "Pan", "Huevos", "Tomates"),
                primera.getVistaPrevia().stream().map(ProductoVistaPreviaResponse::getNombre).toList());
        ListaInicioResponse sinProductos = listas.stream().filter(l -> l.getListaId() == 2L).findFirst().orElseThrow();
        assertEquals(0, sinProductos.getProductosTotales());
        assertTrue(sinProductos.getVistaPrevia().isEmpty());
    }

    private Lista lista(Long id, String nombre, Grupo grupo, LocalDateTime creada) {
        Lista lista = new Lista();
        lista.setListaId(id);
        lista.setNombre(nombre);
        lista.setFechaCreacion(creada);
        lista.setGrupo(grupo);
        return lista;
    }

    private Grupo grupo(Long id, String nombre) {
        Grupo grupo = new Grupo();
        grupo.setGrupoId(id);
        grupo.setNombre(nombre);
        return grupo;
    }

    private Producto producto(Long id, String nombre, Lista lista) {
        Producto producto = new Producto();
        producto.setProductoId(id);
        producto.setNombre(nombre);
        producto.setLista(lista);
        return producto;
    }

    private Anclaje anclaje(Long listaId, LocalDateTime fecha) {
        return new Anclaje() {
            @Override
            public Long getListaId() {
                return listaId;
            }

            @Override
            public LocalDateTime getFechaAnclado() {
                return fecha;
            }
        };
    }

    private ActividadLista actividad(Long listaId, LocalDateTime anadido, LocalDateTime compra) {
        return new ActividadLista() {
            @Override
            public Long getListaId() {
                return listaId;
            }

            @Override
            public LocalDateTime getUltimoAnadido() {
                return anadido;
            }

            @Override
            public LocalDateTime getUltimaCompra() {
                return compra;
            }
        };
    }

    private RecuentoProductos recuento(Long listaId, long totales, long pendientes) {
        return new RecuentoProductos() {
            @Override
            public Long getListaId() {
                return listaId;
            }

            @Override
            public long getTotales() {
                return totales;
            }

            @Override
            public long getPendientes() {
                return pendientes;
            }
        };
    }
}
