package com.pabei.Despensa.application.service;

import com.pabei.Despensa.application.services.ListasService;
import com.pabei.Despensa.domain.dto.ListaRequest;
import com.pabei.Despensa.domain.dto.ListaResponse;
import com.pabei.Despensa.domain.exceptions.GrupoNoAutorizadoException;
import com.pabei.Despensa.domain.exceptions.GrupoNoEncontradoException;
import com.pabei.Despensa.domain.exceptions.ListaConflictoException;
import com.pabei.Despensa.domain.exceptions.ListaNoEncontradaException;
import com.pabei.Despensa.domain.model.Grupo;
import com.pabei.Despensa.domain.model.Lista;
import com.pabei.Despensa.domain.model.ListaAnclada;
import com.pabei.Despensa.domain.model.TipoLista;
import com.pabei.Despensa.domain.model.Usuario;
import com.pabei.Despensa.domain.repository.GrupoRepository;
import com.pabei.Despensa.domain.repository.ListaAncladaRepository;
import com.pabei.Despensa.domain.repository.ListaRepository;
import com.pabei.Despensa.domain.repository.ProductoRepository;
import com.pabei.Despensa.domain.repository.ProductoRepository.RecuentoProductos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListasServiceTest {

    @Mock
    private GrupoRepository grupoRepository;

    @Mock
    private ListaRepository listaRepository;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private ListaAncladaRepository listaAncladaRepository;

    @InjectMocks
    private ListasService listasService;

    private final Usuario ana = usuario(1L, "Ana");
    private final Grupo casa = grupo(10L, ana);

    @Test
    void crearListaSinTipoEsDeCompraYSeAnadeAlGrupo() {
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));
        when(listaRepository.save(any(Lista.class))).thenAnswer(invocacion -> {
            Lista lista = invocacion.getArgument(0);
            lista.setListaId(5L);
            return lista;
        });

        ListaResponse response = listasService.crearLista(10L, 1L,
                new ListaRequest("  Compra semanal ", "  ", null, LocalDate.of(2030, 1, 1)));

        assertEquals(5L, response.getListaId());
        assertEquals(10L, response.getGrupoId());
        assertEquals("Compra semanal", response.getNombre());
        assertNull(response.getDescripcion(), "La descripción en blanco se guarda como null");
        assertEquals(TipoLista.COMPRA, response.getTipo());
        assertNull(response.getFechaEvento(), "Una lista de la compra no guarda fecha");
        assertEquals(0, response.getProductosTotales());
        assertEquals(1, casa.getListas().size());
        assertSame(casa, casa.getListas().iterator().next().getGrupo());
    }

    @Test
    void crearEventoGuardaSuFecha() {
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));
        when(listaRepository.save(any(Lista.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        ListaResponse response = listasService.crearLista(10L, 1L,
                new ListaRequest("Barbacoa", "En el pueblo", TipoLista.EVENTO, LocalDate.of(2030, 6, 21)));

        assertEquals(TipoLista.EVENTO, response.getTipo());
        assertEquals(LocalDate.of(2030, 6, 21), response.getFechaEvento());
        assertEquals("En el pueblo", response.getDescripcion());
    }

    @Test
    void crearListaConNombreRepetidoEnElGrupoDaConflicto() {
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));
        when(listaRepository.existsByGrupoGrupoIdAndNombreIgnoreCase(10L, "Desayuno")).thenReturn(true);

        assertThrows(ListaConflictoException.class, () ->
                listasService.crearLista(10L, 1L, new ListaRequest(" Desayuno ", null, null, null)));
        verify(listaRepository, never()).save(any());
    }

    @Test
    void quienNoEsMiembroNoPuedeVerNiCrearListas() {
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));

        assertThrows(GrupoNoAutorizadoException.class, () -> listasService.listarListas(10L, 2L));
        assertThrows(GrupoNoAutorizadoException.class, () ->
                listasService.crearLista(10L, 2L, new ListaRequest("Mía", null, null, null)));
        verifyNoInteractions(listaRepository);
    }

    @Test
    void grupoInexistenteDa404() {
        when(grupoRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(GrupoNoEncontradoException.class, () -> listasService.listarListas(99L, 1L));
    }

    @Test
    void listarIncluyeElRecuentoDeProductosYPoneLosProximosEventosPrimero() {
        LocalDate hoy = LocalDate.now();
        Lista antigua = lista(1L, "Limpieza", TipoLista.COMPRA, null, LocalDateTime.of(2025, 1, 1, 10, 0));
        Lista reciente = lista(2L, "Compra semanal", TipoLista.COMPRA, null, LocalDateTime.of(2025, 3, 1, 10, 0));
        Lista eventoLejano = lista(3L, "Navidad", TipoLista.EVENTO, hoy.plusMonths(2), LocalDateTime.of(2024, 1, 1, 10, 0));
        Lista eventoCercano = lista(4L, "Barbacoa", TipoLista.EVENTO, hoy, LocalDateTime.of(2024, 1, 1, 10, 0));
        Lista eventoPasado = lista(5L, "Cumple", TipoLista.EVENTO, hoy.minusDays(1), LocalDateTime.of(2025, 2, 1, 10, 0));
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));
        when(listaRepository.findByGrupoGrupoId(10L))
                .thenReturn(List.of(antigua, reciente, eventoLejano, eventoCercano, eventoPasado));
        when(productoRepository.contarPorLista(anyCollection())).thenReturn(List.of(recuento(2L, 5, 3)));

        List<ListaResponse> listas = listasService.listarListas(10L, 1L);

        assertEquals(List.of("Barbacoa", "Navidad", "Compra semanal", "Cumple", "Limpieza"),
                listas.stream().map(ListaResponse::getNombre).toList());
        ListaResponse compraSemanal = listas.get(2);
        assertEquals(5, compraSemanal.getProductosTotales());
        assertEquals(3, compraSemanal.getProductosPendientes());
        assertEquals(0, listas.get(0).getProductosTotales(), "Sin productos el recuento es 0");
    }

    @Test
    void listarIndicaQueListasTieneAncladasElUsuario() {
        Lista limpieza = lista(1L, "Limpieza", TipoLista.COMPRA, null, LocalDateTime.of(2025, 1, 1, 10, 0));
        Lista compra = lista(2L, "Compra semanal", TipoLista.COMPRA, null, LocalDateTime.of(2025, 3, 1, 10, 0));
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));
        when(listaRepository.findByGrupoGrupoId(10L)).thenReturn(List.of(limpieza, compra));
        when(listaAncladaRepository.listasAncladas(1L, List.of(1L, 2L))).thenReturn(List.of(1L));

        List<ListaResponse> listas = listasService.listarListas(10L, 1L);

        assertFalse(listas.get(0).isAnclada(), "Compra semanal no está anclada");
        assertTrue(listas.get(1).isAnclada(), "Limpieza sí");
    }

    @Test
    void anclarGuardaElAnclajeDelUsuario() {
        Lista desayuno = lista(4L, "Desayuno", TipoLista.COMPRA, null, LocalDateTime.now());
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));
        when(listaRepository.findByListaIdAndGrupoGrupoId(4L, 10L)).thenReturn(Optional.of(desayuno));
        when(listaAncladaRepository.findByUsuarioUsuarioIdAndListaListaId(1L, 4L)).thenReturn(Optional.empty());

        listasService.anclarLista(10L, 4L, 1L);

        ArgumentCaptor<ListaAnclada> guardada = ArgumentCaptor.forClass(ListaAnclada.class);
        verify(listaAncladaRepository).save(guardada.capture());
        assertSame(ana, guardada.getValue().getUsuario());
        assertSame(desayuno, guardada.getValue().getLista());
    }

    @Test
    void anclarUnaListaYaAncladaNoLaDuplica() {
        Lista desayuno = lista(4L, "Desayuno", TipoLista.COMPRA, null, LocalDateTime.now());
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));
        when(listaRepository.findByListaIdAndGrupoGrupoId(4L, 10L)).thenReturn(Optional.of(desayuno));
        when(listaAncladaRepository.findByUsuarioUsuarioIdAndListaListaId(1L, 4L))
                .thenReturn(Optional.of(new ListaAnclada(ana, desayuno)));

        listasService.anclarLista(10L, 4L, 1L);

        verify(listaAncladaRepository, never()).save(any());
    }

    @Test
    void soloLosMiembrosAnclanListasDelGrupo() {
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));
        when(listaRepository.findByListaIdAndGrupoGrupoId(7L, 10L)).thenReturn(Optional.empty());

        assertThrows(GrupoNoAutorizadoException.class, () -> listasService.anclarLista(10L, 4L, 2L));
        assertThrows(GrupoNoAutorizadoException.class, () -> listasService.desanclarLista(10L, 4L, 2L));
        assertThrows(ListaNoEncontradaException.class, () -> listasService.anclarLista(10L, 7L, 1L));
        verify(listaAncladaRepository, never()).save(any());
    }

    @Test
    void desanclarBorraElAnclajeSiExiste() {
        Lista desayuno = lista(4L, "Desayuno", TipoLista.COMPRA, null, LocalDateTime.now());
        ListaAnclada anclaje = new ListaAnclada(ana, desayuno);
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));
        when(listaRepository.findByListaIdAndGrupoGrupoId(4L, 10L)).thenReturn(Optional.of(desayuno));
        when(listaAncladaRepository.findByUsuarioUsuarioIdAndListaListaId(1L, 4L)).thenReturn(Optional.of(anclaje));

        listasService.desanclarLista(10L, 4L, 1L);

        verify(listaAncladaRepository).delete(anclaje);
    }

    @Test
    void listarUnGrupoSinListasNoConsultaProductos() {
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));
        when(listaRepository.findByGrupoGrupoId(10L)).thenReturn(List.of());

        assertTrue(listasService.listarListas(10L, 1L).isEmpty());
        verifyNoInteractions(productoRepository);
    }

    @Test
    void editarCambiaLosDatosYQuitaLaFechaSiDejaDeSerEvento() {
        Lista barbacoa = lista(4L, "Barbacoa", TipoLista.EVENTO, LocalDate.of(2030, 6, 21), LocalDateTime.now());
        casa.agregarLista(barbacoa);
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));
        when(listaRepository.findByListaIdAndGrupoGrupoId(4L, 10L)).thenReturn(Optional.of(barbacoa));
        when(listaRepository.save(barbacoa)).thenReturn(barbacoa);
        when(productoRepository.contarPorLista(List.of(4L))).thenReturn(List.of(recuento(4L, 2, 0)));

        ListaResponse response = listasService.editarLista(10L, 4L, 1L,
                new ListaRequest(" Compra del finde ", "Para el sábado", TipoLista.COMPRA, LocalDate.of(2030, 6, 21)));

        assertEquals("Compra del finde", barbacoa.getNombre());
        assertEquals("Para el sábado", barbacoa.getDescripcion());
        assertEquals(TipoLista.COMPRA, barbacoa.getTipo());
        assertNull(barbacoa.getFechaEvento());
        assertEquals(2, response.getProductosTotales());
        assertEquals(0, response.getProductosPendientes());
    }

    @Test
    void editarConElNombreDeOtraListaDelGrupoDaConflicto() {
        Lista desayuno = lista(4L, "Desayuno", TipoLista.COMPRA, null, LocalDateTime.now());
        casa.agregarLista(desayuno);
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));
        when(listaRepository.findByListaIdAndGrupoGrupoId(4L, 10L)).thenReturn(Optional.of(desayuno));
        when(listaRepository.existsByGrupoGrupoIdAndNombreIgnoreCaseAndListaIdNot(10L, "Limpieza", 4L))
                .thenReturn(true);

        assertThrows(ListaConflictoException.class, () ->
                listasService.editarLista(10L, 4L, 1L, new ListaRequest("Limpieza", null, null, null)));
        assertEquals("Desayuno", desayuno.getNombre());
    }

    @Test
    void editarOBorrarUnaListaDeOtroGrupoDa404() {
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));
        when(listaRepository.findByListaIdAndGrupoGrupoId(7L, 10L)).thenReturn(Optional.empty());

        assertThrows(ListaNoEncontradaException.class, () ->
                listasService.editarLista(10L, 7L, 1L, new ListaRequest("Otra", null, null, null)));
        assertThrows(ListaNoEncontradaException.class, () -> listasService.borrarLista(10L, 7L, 1L));
    }

    @Test
    void verUnaListaTraeSuRecuentoDeProductos() {
        Lista desayuno = lista(4L, "Desayuno", TipoLista.COMPRA, null, LocalDateTime.now());
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));
        when(listaRepository.findByListaIdAndGrupoGrupoId(4L, 10L)).thenReturn(Optional.of(desayuno));
        when(productoRepository.contarPorLista(List.of(4L))).thenReturn(List.of(recuento(4L, 3, 2)));

        ListaResponse response = listasService.verLista(10L, 4L, 1L);

        assertEquals("Desayuno", response.getNombre());
        assertEquals(3, response.getProductosTotales());
        assertEquals(2, response.getProductosPendientes());
    }

    @Test
    void verUnaListaDeOtroGrupoOSinSerMiembroFalla() {
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));
        when(listaRepository.findByListaIdAndGrupoGrupoId(7L, 10L)).thenReturn(Optional.empty());

        assertThrows(ListaNoEncontradaException.class, () -> listasService.verLista(10L, 7L, 1L));
        assertThrows(GrupoNoAutorizadoException.class, () -> listasService.verLista(10L, 7L, 2L));
    }

    @Test
    void borrarQuitaLaListaDelGrupo() {
        Lista desayuno = lista(4L, "Desayuno", TipoLista.COMPRA, null, LocalDateTime.now());
        casa.agregarLista(desayuno);
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));
        when(listaRepository.findByListaIdAndGrupoGrupoId(4L, 10L)).thenReturn(Optional.of(desayuno));

        listasService.borrarLista(10L, 4L, 1L);

        assertFalse(casa.getListas().contains(desayuno));
        assertNull(desayuno.getGrupo());
        verify(listaAncladaRepository).borrarAnclajesDeLista(4L);
    }

    private Lista lista(Long id, String nombre, TipoLista tipo, LocalDate fechaEvento, LocalDateTime creada) {
        Lista lista = new Lista();
        lista.setListaId(id);
        lista.setNombre(nombre);
        lista.setTipo(tipo);
        lista.setFechaEvento(fechaEvento);
        lista.setFechaCreacion(creada);
        lista.setGrupo(casa);
        return lista;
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
