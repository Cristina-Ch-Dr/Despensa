package com.pabei.Despensa.application.service;

import com.pabei.Despensa.application.services.InvitacionesGrupoService;
import com.pabei.Despensa.domain.dto.InvitacionGrupoResponse;
import com.pabei.Despensa.domain.exceptions.GrupoConflictoException;
import com.pabei.Despensa.domain.exceptions.GrupoNoAutorizadoException;
import com.pabei.Despensa.domain.exceptions.GrupoNoEncontradoException;
import com.pabei.Despensa.domain.exceptions.InvitacionGrupoInvalidaException;
import com.pabei.Despensa.domain.exceptions.InvitacionGrupoNoEncontradaException;
import com.pabei.Despensa.domain.model.EstadoInvitacionGrupo;
import com.pabei.Despensa.domain.model.Grupo;
import com.pabei.Despensa.domain.model.InvitacionGrupo;
import com.pabei.Despensa.domain.model.Usuario;
import com.pabei.Despensa.domain.repository.GrupoRepository;
import com.pabei.Despensa.domain.repository.InvitacionGrupoRepository;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InvitacionesGrupoServiceTest {

    @Mock
    private GrupoRepository grupoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private InvitacionGrupoRepository invitacionGrupoRepository;

    @InjectMocks
    private InvitacionesGrupoService service;

    @Test
    void invitarAmigosCreaUnaInvitacionPendientePorAmigoSinDuplicados() {
        Usuario ana = usuario(1L, "Ana");
        Usuario bea = usuario(2L, "Bea");
        Usuario carlos = usuario(3L, "Carlos");
        hacerAmigos(ana, bea);
        hacerAmigos(ana, carlos);
        Grupo casa = grupo(7L, ana);
        when(grupoRepository.findById(7L)).thenReturn(Optional.of(casa));
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(ana));
        when(invitacionGrupoRepository.saveAll(anyList())).thenAnswer(invocacion -> invocacion.getArgument(0));

        List<InvitacionGrupoResponse> invitaciones = service.invitarAmigos(7L, 1L, List.of(3L, 2L, 3L));

        assertEquals(List.of(3L, 2L), invitaciones.stream().map(i -> i.getInvitado().getUsuarioId()).toList());
        assertTrue(invitaciones.stream().allMatch(i -> i.getEstado() == EstadoInvitacionGrupo.PENDIENTE));
        assertTrue(invitaciones.stream().allMatch(i -> i.getInvitante().getUsuarioId().equals(1L)));
        assertEquals("Casa", invitaciones.getFirst().getNombreGrupo());
        assertEquals(1, casa.getUsuarios().size(), "Invitar no añade al grupo hasta que se acepta");
    }

    @Test
    void cualquierMiembroPuedeInvitarASusAmigos() {
        Usuario ana = usuario(1L, "Ana");
        Usuario bea = usuario(2L, "Bea");
        Usuario carlos = usuario(3L, "Carlos");
        hacerAmigos(bea, carlos);
        Grupo casa = grupo(7L, ana);
        casa.agregarMiembro(bea);
        when(grupoRepository.findById(7L)).thenReturn(Optional.of(casa));
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(bea));
        when(invitacionGrupoRepository.saveAll(anyList())).thenAnswer(invocacion -> invocacion.getArgument(0));

        List<InvitacionGrupoResponse> invitaciones = service.invitarAmigos(7L, 2L, List.of(3L));

        assertEquals(1, invitaciones.size());
        assertEquals(2L, invitaciones.getFirst().getInvitante().getUsuarioId());
    }

    @Test
    void invitarAUnGrupoInexistenteLanzaNoEncontrado() {
        when(grupoRepository.findById(7L)).thenReturn(Optional.empty());

        assertThrows(GrupoNoEncontradoException.class, () -> service.invitarAmigos(7L, 1L, List.of(2L)));
    }

    @Test
    void quienNoEsMiembroNoPuedeInvitar() {
        when(grupoRepository.findById(7L)).thenReturn(Optional.of(grupo(7L, usuario(1L, "Ana"))));

        assertThrows(GrupoNoAutorizadoException.class, () -> service.invitarAmigos(7L, 2L, List.of(3L)));
        verify(invitacionGrupoRepository, never()).saveAll(anyList());
    }

    @Test
    void soloSePuedeInvitarAAmigosYNoSeInvitaANadieSiAlgunoNoLoEs() {
        Usuario ana = usuario(1L, "Ana");
        hacerAmigos(ana, usuario(2L, "Bea"));
        when(grupoRepository.findById(7L)).thenReturn(Optional.of(grupo(7L, ana)));
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(ana));

        assertThrows(InvitacionGrupoInvalidaException.class, () -> service.invitarAmigos(7L, 1L, List.of(2L, 99L)));
        verify(invitacionGrupoRepository, never()).saveAll(anyList());
    }

    @Test
    void invitarAQuienYaEsMiembroLanzaConflicto() {
        Usuario ana = usuario(1L, "Ana");
        Usuario bea = usuario(2L, "Bea");
        hacerAmigos(ana, bea);
        Grupo casa = grupo(7L, ana);
        casa.agregarMiembro(bea);
        when(grupoRepository.findById(7L)).thenReturn(Optional.of(casa));
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(ana));

        GrupoConflictoException error = assertThrows(GrupoConflictoException.class,
                () -> service.invitarAmigos(7L, 1L, List.of(2L)));
        assertEquals("Ya forman parte del grupo: Bea.", error.getMessage());
    }

    @Test
    void invitarAQuienYaTieneUnaInvitacionPendienteLanzaConflicto() {
        Usuario ana = usuario(1L, "Ana");
        hacerAmigos(ana, usuario(2L, "Bea"));
        when(grupoRepository.findById(7L)).thenReturn(Optional.of(grupo(7L, ana)));
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(ana));
        when(invitacionGrupoRepository.existsByGrupo_GrupoIdAndInvitado_UsuarioIdAndEstado(
                7L, 2L, EstadoInvitacionGrupo.PENDIENTE)).thenReturn(true);

        GrupoConflictoException error = assertThrows(GrupoConflictoException.class,
                () -> service.invitarAmigos(7L, 1L, List.of(2L)));
        assertEquals("Ya tienen una invitación pendiente a este grupo: Bea.", error.getMessage());
        verify(invitacionGrupoRepository, never()).saveAll(anyList());
    }

    @Test
    void listarPendientesDelGrupoSoloParaMiembros() {
        when(grupoRepository.findById(7L)).thenReturn(Optional.of(grupo(7L, usuario(1L, "Ana"))));

        assertThrows(GrupoNoAutorizadoException.class, () -> service.listarPendientesDelGrupo(7L, 2L));
    }

    @Test
    void aceptarInvitacionAnadeAlInvitadoAlGrupoYLaMarcaAceptada() {
        Usuario ana = usuario(1L, "Ana");
        Usuario bea = usuario(2L, "Bea");
        Grupo casa = grupo(7L, ana);
        InvitacionGrupo invitacion = invitacion(5L, casa, ana, bea);
        when(invitacionGrupoRepository.findById(5L)).thenReturn(Optional.of(invitacion));
        when(invitacionGrupoRepository.save(any(InvitacionGrupo.class))).thenAnswer(i -> i.getArgument(0));

        InvitacionGrupoResponse response = service.aceptarInvitacion(5L, 2L);

        assertEquals(EstadoInvitacionGrupo.ACEPTADA, response.getEstado());
        assertTrue(casa.getUsuarios().contains(bea));
        assertTrue(bea.getGrupos().contains(casa), "Usuario es el lado propietario de usuario_grupo");
    }

    @Test
    void rechazarInvitacionNoAnadeAlGrupo() {
        Usuario ana = usuario(1L, "Ana");
        Usuario bea = usuario(2L, "Bea");
        Grupo casa = grupo(7L, ana);
        when(invitacionGrupoRepository.findById(5L)).thenReturn(Optional.of(invitacion(5L, casa, ana, bea)));
        when(invitacionGrupoRepository.save(any(InvitacionGrupo.class))).thenAnswer(i -> i.getArgument(0));

        InvitacionGrupoResponse response = service.rechazarInvitacion(5L, 2L);

        ArgumentCaptor<InvitacionGrupo> guardada = ArgumentCaptor.forClass(InvitacionGrupo.class);
        verify(invitacionGrupoRepository).save(guardada.capture());
        assertEquals(EstadoInvitacionGrupo.RECHAZADA, guardada.getValue().getEstado());
        assertEquals(EstadoInvitacionGrupo.RECHAZADA, response.getEstado());
        assertFalse(casa.getUsuarios().contains(bea));
    }

    @Test
    void soloElInvitadoPuedeResponder() {
        Usuario ana = usuario(1L, "Ana");
        Usuario bea = usuario(2L, "Bea");
        when(invitacionGrupoRepository.findById(5L))
                .thenReturn(Optional.of(invitacion(5L, grupo(7L, ana), ana, bea)));

        assertThrows(GrupoNoAutorizadoException.class, () -> service.aceptarInvitacion(5L, 1L));
        assertThrows(GrupoNoAutorizadoException.class, () -> service.rechazarInvitacion(5L, 1L));
    }

    @Test
    void noSePuedeResponderDosVeces() {
        Usuario ana = usuario(1L, "Ana");
        Usuario bea = usuario(2L, "Bea");
        InvitacionGrupo invitacion = invitacion(5L, grupo(7L, ana), ana, bea);
        invitacion.setEstado(EstadoInvitacionGrupo.RECHAZADA);
        when(invitacionGrupoRepository.findById(5L)).thenReturn(Optional.of(invitacion));

        assertThrows(GrupoConflictoException.class, () -> service.aceptarInvitacion(5L, 2L));
    }

    @Test
    void responderUnaInvitacionInexistenteLanzaNoEncontrada() {
        when(invitacionGrupoRepository.findById(5L)).thenReturn(Optional.empty());

        assertThrows(InvitacionGrupoNoEncontradaException.class, () -> service.aceptarInvitacion(5L, 2L));
    }

    @Test
    void cualquierMiembroPuedeCancelarUnaInvitacionPendienteAunqueNoLaEnviara() {
        Usuario ana = usuario(1L, "Ana");
        Usuario bea = usuario(2L, "Bea");
        Usuario carlos = usuario(3L, "Carlos");
        Grupo casa = grupo(7L, ana);
        casa.agregarMiembro(bea);
        InvitacionGrupo invitacion = invitacion(10L, casa, ana, carlos);
        when(invitacionGrupoRepository.findById(10L)).thenReturn(Optional.of(invitacion));

        service.cancelarInvitacion(10L, 2L);

        verify(invitacionGrupoRepository).delete(invitacion);
        assertFalse(casa.getUsuarios().contains(carlos));
    }

    @Test
    void cancelarInvitacionSinSerMiembroLanzaNoAutorizado() {
        Usuario ana = usuario(1L, "Ana");
        Usuario carlos = usuario(3L, "Carlos");
        InvitacionGrupo invitacion = invitacion(10L, grupo(7L, ana), ana, carlos);
        when(invitacionGrupoRepository.findById(10L)).thenReturn(Optional.of(invitacion));

        // Ni siquiera la persona invitada: ella la rechaza, no la cancela.
        assertThrows(GrupoNoAutorizadoException.class, () -> service.cancelarInvitacion(10L, 3L));
        verify(invitacionGrupoRepository, never()).delete(any());
    }

    @Test
    void cancelarInvitacionYaRespondidaLanzaConflicto() {
        Usuario ana = usuario(1L, "Ana");
        Usuario carlos = usuario(3L, "Carlos");
        InvitacionGrupo invitacion = invitacion(10L, grupo(7L, ana), ana, carlos);
        invitacion.setEstado(EstadoInvitacionGrupo.RECHAZADA);
        when(invitacionGrupoRepository.findById(10L)).thenReturn(Optional.of(invitacion));

        assertThrows(GrupoConflictoException.class, () -> service.cancelarInvitacion(10L, 1L));
        verify(invitacionGrupoRepository, never()).delete(any());
    }

    @Test
    void cancelarInvitacionInexistenteLanzaNoEncontrada() {
        when(invitacionGrupoRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(InvitacionGrupoNoEncontradaException.class, () -> service.cancelarInvitacion(99L, 1L));
    }

    private Grupo grupo(Long id, Usuario creador) {
        Grupo grupo = new Grupo();
        grupo.setGrupoId(id);
        grupo.setNombre("Casa");
        grupo.agregarMiembro(creador);
        return grupo;
    }

    private InvitacionGrupo invitacion(Long id, Grupo grupo, Usuario invitante, Usuario invitado) {
        InvitacionGrupo invitacion = new InvitacionGrupo();
        invitacion.setInvitacionId(id);
        invitacion.setGrupo(grupo);
        invitacion.setInvitante(invitante);
        invitacion.setInvitado(invitado);
        return invitacion;
    }

    private void hacerAmigos(Usuario primero, Usuario segundo) {
        primero.getAmigos().add(segundo);
        segundo.getAmigos().add(primero);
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
