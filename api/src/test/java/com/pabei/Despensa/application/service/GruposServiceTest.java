package com.pabei.Despensa.application.service;

import com.pabei.Despensa.application.services.GruposService;
import com.pabei.Despensa.domain.dto.GrupoResponse;
import com.pabei.Despensa.domain.exceptions.GrupoConflictoException;
import com.pabei.Despensa.domain.exceptions.GrupoNoAutorizadoException;
import com.pabei.Despensa.domain.exceptions.GrupoNoEncontradoException;
import com.pabei.Despensa.domain.exceptions.UsuarioNoEncontradoException;
import com.pabei.Despensa.domain.model.Grupo;
import com.pabei.Despensa.domain.model.Lista;
import com.pabei.Despensa.domain.model.Usuario;
import com.pabei.Despensa.domain.repository.GrupoRepository;
import com.pabei.Despensa.domain.repository.InvitacionGrupoRepository;
import com.pabei.Despensa.domain.repository.ListaAncladaRepository;
import com.pabei.Despensa.domain.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GruposServiceTest {

    @Mock
    private GrupoRepository grupoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private InvitacionGrupoRepository invitacionGrupoRepository;

    @Mock
    private ListaAncladaRepository listaAncladaRepository;

    @InjectMocks
    private GruposService gruposService;

    @Test
    void crearGrupoAnadeAlCreadorComoMiembro() {
        Usuario ana = usuario(1L, "Ana");
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(ana));
        when(grupoRepository.existsByNombreIgnoreCaseAndUsuariosUsuarioId("Casa", 1L)).thenReturn(false);
        when(grupoRepository.save(any(Grupo.class))).thenAnswer(invocacion -> {
            Grupo grupo = invocacion.getArgument(0);
            grupo.setGrupoId(7L);
            return grupo;
        });

        GrupoResponse response = gruposService.crearGrupo(1L, "  Casa  ", "  La compra de casa ");

        ArgumentCaptor<Grupo> guardado = ArgumentCaptor.forClass(Grupo.class);
        verify(grupoRepository).save(guardado.capture());
        Grupo grupo = guardado.getValue();
        assertEquals("Casa", grupo.getNombre());
        assertEquals("La compra de casa", grupo.getDescripcion());
        assertTrue(grupo.getUsuarios().contains(ana));
        assertTrue(ana.getGrupos().contains(grupo), "Usuario es el lado propietario de usuario_grupo");

        assertEquals(7L, response.getGrupoId());
        assertEquals(List.of(1L), response.getMiembros().stream().map(m -> m.getUsuarioId()).toList());
        assertEquals(0, response.getNumeroListas());
    }

    @Test
    void crearGrupoConDescripcionEnBlancoLaGuardaComoNull() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(usuario(1L, "Ana")));
        when(grupoRepository.save(any(Grupo.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        GrupoResponse response = gruposService.crearGrupo(1L, "Casa", "   ");

        assertNull(response.getDescripcion());
    }

    @Test
    void crearGrupoConNombreRepetidoEntreMisGruposLanzaConflicto() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(usuario(1L, "Ana")));
        when(grupoRepository.existsByNombreIgnoreCaseAndUsuariosUsuarioId("Casa", 1L)).thenReturn(true);

        assertThrows(GrupoConflictoException.class, () -> gruposService.crearGrupo(1L, "Casa", null));
        verify(grupoRepository, never()).save(any());
    }

    @Test
    void crearGrupoConUsuarioInexistenteLanzaNoEncontrado() {
        when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(UsuarioNoEncontradoException.class, () -> gruposService.crearGrupo(99L, "Casa", null));
        verify(grupoRepository, never()).save(any());
    }

    @Test
    void listarGruposMapeaMiembrosOrdenadosPorNombreYCuentaListas() {
        Usuario ana = usuario(1L, "Ana");
        Usuario carlos = usuario(3L, "carlos");
        Usuario bea = usuario(2L, "Bea");
        Grupo casa = new Grupo();
        casa.setGrupoId(1L);
        casa.setNombre("Casa");
        casa.agregarMiembro(carlos);
        casa.agregarMiembro(ana);
        casa.agregarMiembro(bea);
        casa.agregarLista(new Lista());
        casa.agregarLista(new Lista());
        when(grupoRepository.findGruposDelUsuario(1L)).thenReturn(List.of(casa));

        List<GrupoResponse> grupos = gruposService.listarGrupos(1L);

        assertEquals(1, grupos.size());
        GrupoResponse grupo = grupos.getFirst();
        assertEquals("Casa", grupo.getNombre());
        assertEquals(List.of("Ana", "Bea", "carlos"), grupo.getMiembros().stream().map(m -> m.getNombre()).toList());
        assertEquals(2, grupo.getNumeroListas());
    }

    @Test
    void obtenerGrupoDevuelveElGrupoASusMiembros() {
        Usuario ana = usuario(1L, "Ana");
        Grupo casa = grupo(7L, "Casa", ana);
        casa.agregarLista(new Lista());
        when(grupoRepository.findById(7L)).thenReturn(Optional.of(casa));

        GrupoResponse response = gruposService.obtenerGrupo(7L, 1L);

        assertEquals("Casa", response.getNombre());
        assertEquals(1, response.getNumeroListas());
    }

    @Test
    void obtenerGrupoDelQueNoSoyMiembroLanzaNoAutorizado() {
        when(grupoRepository.findById(7L)).thenReturn(Optional.of(grupo(7L, "Casa", usuario(1L, "Ana"))));

        assertThrows(GrupoNoAutorizadoException.class, () -> gruposService.obtenerGrupo(7L, 2L));
    }

    @Test
    void editarGrupoCambiaNombreYDescripcionLimpios() {
        Usuario ana = usuario(1L, "Ana");
        Grupo casa = grupo(7L, "Casa", ana);
        casa.setDescripcion("Antigua");
        when(grupoRepository.findById(7L)).thenReturn(Optional.of(casa));
        when(grupoRepository.existsByNombreIgnoreCaseAndUsuariosUsuarioIdAndGrupoIdNot("Piso", 1L, 7L))
                .thenReturn(false);
        when(grupoRepository.save(casa)).thenReturn(casa);

        GrupoResponse response = gruposService.editarGrupo(7L, 1L, "  Piso ", "   ");

        assertEquals("Piso", casa.getNombre());
        assertNull(casa.getDescripcion());
        assertEquals("Piso", response.getNombre());
        assertEquals(7L, response.getGrupoId());
    }

    @Test
    void editarGrupoPermiteCambiarSoloLasMayusculasDeSuPropioNombre() {
        Usuario ana = usuario(1L, "Ana");
        Grupo casa = grupo(7L, "casa", ana);
        when(grupoRepository.findById(7L)).thenReturn(Optional.of(casa));
        when(grupoRepository.save(casa)).thenReturn(casa);

        gruposService.editarGrupo(7L, 1L, "Casa", null);

        // La comprobación excluye el propio grupo: renombrarlo a sí mismo no es un conflicto.
        verify(grupoRepository).existsByNombreIgnoreCaseAndUsuariosUsuarioIdAndGrupoIdNot("Casa", 1L, 7L);
        assertEquals("Casa", casa.getNombre());
    }

    @Test
    void editarGrupoConNombreDeOtroDeMisGruposLanzaConflicto() {
        Usuario ana = usuario(1L, "Ana");
        Grupo casa = grupo(7L, "Casa", ana);
        when(grupoRepository.findById(7L)).thenReturn(Optional.of(casa));
        when(grupoRepository.existsByNombreIgnoreCaseAndUsuariosUsuarioIdAndGrupoIdNot("Piso", 1L, 7L))
                .thenReturn(true);

        assertThrows(GrupoConflictoException.class, () -> gruposService.editarGrupo(7L, 1L, "Piso", null));
        assertEquals("Casa", casa.getNombre());
        verify(grupoRepository, never()).save(any());
    }

    @Test
    void editarGrupoDelQueNoSoyMiembroLanzaNoAutorizado() {
        Grupo casa = grupo(7L, "Casa", usuario(1L, "Ana"));
        when(grupoRepository.findById(7L)).thenReturn(Optional.of(casa));

        assertThrows(GrupoNoAutorizadoException.class, () -> gruposService.editarGrupo(7L, 2L, "Piso", null));
        verify(grupoRepository, never()).save(any());
    }

    @Test
    void editarGrupoInexistenteLanzaNoEncontrado() {
        when(grupoRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(GrupoNoEncontradoException.class, () -> gruposService.editarGrupo(99L, 1L, "Piso", null));
    }

    @Test
    void salirDelGrupoQuitaAlUsuarioDeAmbosLadosYConservaElGrupo() {
        Usuario ana = usuario(1L, "Ana");
        Usuario bea = usuario(2L, "Bea");
        Grupo casa = grupo(7L, "Casa", ana);
        casa.agregarMiembro(bea);
        when(grupoRepository.findById(7L)).thenReturn(Optional.of(casa));

        gruposService.salirDelGrupo(7L, 2L);

        assertEquals(List.of(ana), List.copyOf(casa.getUsuarios()));
        assertFalse(bea.getGrupos().contains(casa), "Usuario es el lado propietario de usuario_grupo");
        verify(grupoRepository, never()).delete(any());
        verify(invitacionGrupoRepository, never()).deleteAllByGrupo_GrupoId(anyLong());
        verify(listaAncladaRepository).borrarAnclajesDelUsuarioEnGrupo(2L, 7L);
        verify(listaAncladaRepository, never()).borrarAnclajesDeGrupo(anyLong());
    }

    @Test
    void salirDelGrupoSiendoElUltimoMiembroBorraElGrupoYSusInvitaciones() {
        Usuario ana = usuario(1L, "Ana");
        Grupo casa = grupo(7L, "Casa", ana);
        when(grupoRepository.findById(7L)).thenReturn(Optional.of(casa));

        gruposService.salirDelGrupo(7L, 1L);

        assertTrue(casa.getUsuarios().isEmpty());
        assertTrue(ana.getGrupos().isEmpty());
        verify(invitacionGrupoRepository).deleteAllByGrupo_GrupoId(7L);
        verify(listaAncladaRepository).borrarAnclajesDeGrupo(7L);
        verify(grupoRepository).delete(casa);
    }

    @Test
    void salirDeUnGrupoDelQueNoSoyMiembroLanzaNoAutorizado() {
        Grupo casa = grupo(7L, "Casa", usuario(1L, "Ana"));
        when(grupoRepository.findById(7L)).thenReturn(Optional.of(casa));

        assertThrows(GrupoNoAutorizadoException.class, () -> gruposService.salirDelGrupo(7L, 2L));
        assertEquals(1, casa.getUsuarios().size());
        verify(grupoRepository, never()).delete(any());
    }

    private Grupo grupo(Long id, String nombre, Usuario miembro) {
        Grupo grupo = new Grupo();
        grupo.setGrupoId(id);
        grupo.setNombre(nombre);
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
