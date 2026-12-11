package com.pabei.Despensa.application.service;

import com.pabei.Despensa.application.services.SugerenciasProductosService;
import com.pabei.Despensa.domain.dto.SugerenciaProductoResponse;
import com.pabei.Despensa.domain.exceptions.GrupoNoAutorizadoException;
import com.pabei.Despensa.domain.exceptions.GrupoNoEncontradoException;
import com.pabei.Despensa.domain.exceptions.ListaNoEncontradaException;
import com.pabei.Despensa.domain.model.Grupo;
import com.pabei.Despensa.domain.model.Lista;
import com.pabei.Despensa.domain.model.OrigenSugerencia;
import com.pabei.Despensa.domain.model.Usuario;
import com.pabei.Despensa.domain.repository.CatalogoProductosRepository;
import com.pabei.Despensa.domain.repository.GrupoRepository;
import com.pabei.Despensa.domain.repository.ListaRepository;
import com.pabei.Despensa.domain.repository.ProductoRepository;
import com.pabei.Despensa.domain.repository.ProductoRepository.NombreUsado;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SugerenciasProductosServiceTest {

    private static final LocalDateTime AYER = LocalDateTime.now().minusDays(1);
    private static final LocalDateTime HACE_UN_MES = LocalDateTime.now().minusMonths(1);

    @Mock
    private GrupoRepository grupoRepository;

    @Mock
    private ListaRepository listaRepository;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private CatalogoProductosRepository catalogoProductos;

    @InjectMocks
    private SugerenciasProductosService sugerenciasService;

    private final Usuario ana = usuario(1L, "Ana");
    private final Grupo casa = grupo(10L, ana);
    private final Lista compra = lista(4L, casa);

    @Test
    void primeroElHistorialDelGrupoYDespuesElCatalogo() {
        prepararListaDeCasa();
        historial(usado("Leche de avena", 1, AYER), usado("Lechuga", 5, HACE_UN_MES));
        catalogo("Lechuga", "Leche", "Leche sin lactosa");

        List<SugerenciaProductoResponse> sugerencias = sugerenciasService.sugerirProductos(10L, 4L, 1L, "lech");

        assertEquals(List.of("Lechuga", "Leche de avena", "Leche", "Leche sin lactosa"), nombres(sugerencias),
                "Del historial, lo más usado primero; del catálogo no se repite lo que ya salió del historial");
        assertEquals(List.of(OrigenSugerencia.HISTORIAL, OrigenSugerencia.HISTORIAL,
                        OrigenSugerencia.CATALOGO, OrigenSugerencia.CATALOGO),
                sugerencias.stream().map(SugerenciaProductoResponse::getOrigen).toList());
    }

    @Test
    void aIgualdadDeUsosVaAntesLoMasReciente() {
        prepararListaDeCasa();
        historial(usado("Pan de molde", 2, HACE_UN_MES), usado("Pan integral", 2, AYER));
        catalogo();

        assertEquals(List.of("Pan integral", "Pan de molde"),
                nombres(sugerenciasService.sugerirProductos(10L, 4L, 1L, "pan")));
    }

    @Test
    void noDistingueTildesNiMayusculasYJuntaLasFormasDeEscribirLoMismo() {
        prepararListaDeCasa();
        historial(usado("platanos", 3, HACE_UN_MES), usado("Plátanos", 1, AYER), usado("Melón", 1, AYER));
        when(catalogoProductos.buscarNombres("plat")).thenReturn(List.of("Plátanos"));

        assertEquals(List.of("Plátanos"), nombres(sugerenciasService.sugerirProductos(10L, 4L, 1L, "  PLAT ")),
                "Se queda la forma usada más recientemente y el catálogo no la repite");
        assertEquals(List.of("Melón"), nombres(sugerenciasService.sugerirProductos(10L, 4L, 1L, "melon")));
    }

    @Test
    void delCatalogoVaAntesLoQueEmpiezaPorElTextoYLuegoPorOrdenAlfabetico() {
        prepararListaDeCasa();
        historial();
        catalogo("Pimienta y sal", "Salmón", "Sal");

        assertEquals(List.of("Sal", "Salmón", "Pimienta y sal"),
                nombres(sugerenciasService.sugerirProductos(10L, 4L, 1L, "SAL")));
        verify(catalogoProductos).buscarNombres("sal");
    }

    @Test
    void losComodinesDeLikeSeBuscanTalCual() {
        prepararListaDeCasa();
        historial();
        catalogo();

        sugerenciasService.sugerirProductos(10L, 4L, 1L, "50%_x");

        verify(catalogoProductos).buscarNombres("50\\%\\_x");
    }

    @Test
    void noSugiereLoQueYaEstaPorComprarEnLaLista() {
        prepararListaDeCasa();
        when(productoRepository.nombresPendientes(4L)).thenReturn(List.of("leche"));
        historial(usado("Leche", 4, AYER));
        catalogo("Leche", "Leche sin lactosa");

        assertEquals(List.of("Leche sin lactosa"), nombres(sugerenciasService.sugerirProductos(10L, 4L, 1L, "le")));
    }

    @Test
    void devuelveComoMuchoOchoSugerencias() {
        prepararListaDeCasa();
        historial();
        catalogo(IntStream.rangeClosed(1, 20).mapToObj(i -> "Queso " + i).toArray(String[]::new));

        assertEquals(8, sugerenciasService.sugerirProductos(10L, 4L, 1L, "queso").size());
    }

    @Test
    void conMenosDeDosLetrasNoSugiereNada() {
        prepararListaDeCasa();

        assertTrue(sugerenciasService.sugerirProductos(10L, 4L, 1L, " l ").isEmpty());
        assertTrue(sugerenciasService.sugerirProductos(10L, 4L, 1L, null).isEmpty());
        verifyNoInteractions(productoRepository, catalogoProductos);
    }

    @Test
    void soloLosMiembrosPidenSugerenciasYSoloDeListasDelGrupo() {
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));
        when(grupoRepository.findById(99L)).thenReturn(Optional.empty());
        when(listaRepository.findByListaIdAndGrupoGrupoId(7L, 10L)).thenReturn(Optional.empty());

        assertThrows(GrupoNoAutorizadoException.class, () -> sugerenciasService.sugerirProductos(10L, 4L, 2L, "leche"));
        assertThrows(ListaNoEncontradaException.class, () -> sugerenciasService.sugerirProductos(10L, 7L, 1L, "leche"));
        assertThrows(GrupoNoEncontradoException.class, () -> sugerenciasService.sugerirProductos(99L, 4L, 1L, "leche"));
        verifyNoInteractions(productoRepository, catalogoProductos);
    }

    private void prepararListaDeCasa() {
        when(grupoRepository.findById(10L)).thenReturn(Optional.of(casa));
        when(listaRepository.findByListaIdAndGrupoGrupoId(4L, 10L)).thenReturn(Optional.of(compra));
        lenient().when(productoRepository.nombresPendientes(4L)).thenReturn(List.of());
    }

    private void historial(NombreUsado... usados) {
        when(productoRepository.nombresUsadosEnGrupo(10L)).thenReturn(List.of(usados));
    }

    private void catalogo(String... nombres) {
        when(catalogoProductos.buscarNombres(anyString())).thenReturn(List.of(nombres));
    }

    private static List<String> nombres(List<SugerenciaProductoResponse> sugerencias) {
        return sugerencias.stream().map(SugerenciaProductoResponse::getNombre).toList();
    }

    private static NombreUsado usado(String nombre, long veces, LocalDateTime ultimaVez) {
        return new Usado(nombre, veces, ultimaVez);
    }

    private record Usado(String getNombre, long getVeces, LocalDateTime getUltimaVez) implements NombreUsado {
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
