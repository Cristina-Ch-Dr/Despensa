package com.pabei.Despensa.application.services;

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
import com.pabei.Despensa.domain.ports.ListasPort;
import com.pabei.Despensa.domain.repository.GrupoRepository;
import com.pabei.Despensa.domain.repository.ListaAncladaRepository;
import com.pabei.Despensa.domain.repository.ListaRepository;
import com.pabei.Despensa.domain.repository.ProductoRepository;
import com.pabei.Despensa.domain.repository.ProductoRepository.RecuentoProductos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class ListasService implements ListasPort {

    private final GrupoRepository grupoRepository;
    private final ListaRepository listaRepository;
    private final ProductoRepository productoRepository;
    private final ListaAncladaRepository listaAncladaRepository;

    @Override
    @Transactional(readOnly = true)
    public List<ListaResponse> listarListas(Long grupoId, Long usuarioId) {
        comprobarMiembro(grupoId, usuarioId);
        List<Lista> listas = listaRepository.findByGrupoGrupoId(grupoId);
        if (listas.isEmpty()) {
            return List.of();
        }

        List<Long> listasIds = listas.stream().map(Lista::getListaId).toList();
        Map<Long, RecuentoProductos> recuentos = productoRepository
                .contarPorLista(listasIds)
                .stream()
                .collect(Collectors.toMap(RecuentoProductos::getListaId, Function.identity()));
        Set<Long> ancladas = Set.copyOf(listaAncladaRepository.listasAncladas(usuarioId, listasIds));

        return listas.stream()
                .sorted(ordenDeListas(LocalDate.now()))
                .map(lista -> mapearLista(lista, recuentos.get(lista.getListaId()), ancladas.contains(lista.getListaId())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ListaResponse verLista(Long grupoId, Long listaId, Long usuarioId) {
        comprobarMiembro(grupoId, usuarioId);
        Lista lista = buscarLista(grupoId, listaId);
        return mapearLista(lista, recuentoDe(listaId), estaAnclada(usuarioId, listaId));
    }

    @Override
    public ListaResponse crearLista(Long grupoId, Long usuarioId, ListaRequest request) {
        Grupo grupo = comprobarMiembro(grupoId, usuarioId);

        String nombre = request.getNombre().trim();
        if (listaRepository.existsByGrupoGrupoIdAndNombreIgnoreCase(grupoId, nombre)) {
            throw new ListaConflictoException("Ya hay una lista llamada \"" + nombre + "\" en este grupo.");
        }

        Lista lista = new Lista();
        aplicarDatos(lista, nombre, request);
        grupo.agregarLista(lista);
        return mapearLista(listaRepository.save(lista), null, false);
    }

    @Override
    public ListaResponse editarLista(Long grupoId, Long listaId, Long usuarioId, ListaRequest request) {
        comprobarMiembro(grupoId, usuarioId);
        Lista lista = buscarLista(grupoId, listaId);

        String nombre = request.getNombre().trim();
        if (listaRepository.existsByGrupoGrupoIdAndNombreIgnoreCaseAndListaIdNot(grupoId, nombre, listaId)) {
            throw new ListaConflictoException("Ya hay otra lista llamada \"" + nombre + "\" en este grupo.");
        }

        aplicarDatos(lista, nombre, request);
        Lista guardada = listaRepository.save(lista);
        return mapearLista(guardada, recuentoDe(listaId), estaAnclada(usuarioId, listaId));
    }

    @Override
    public void borrarLista(Long grupoId, Long listaId, Long usuarioId) {
        Grupo grupo = comprobarMiembro(grupoId, usuarioId);
        Lista lista = buscarLista(grupoId, listaId);
        // Los anclajes apuntan a la lista: se borran antes, sean del miembro que sean.
        listaAncladaRepository.borrarAnclajesDeLista(listaId);
        // orphanRemoval en Grupo.listas borra la lista, y su cascade se lleva los productos.
        grupo.quitarLista(lista);
    }

    @Override
    public void anclarLista(Long grupoId, Long listaId, Long usuarioId) {
        Grupo grupo = comprobarMiembro(grupoId, usuarioId);
        Lista lista = buscarLista(grupoId, listaId);
        if (estaAnclada(usuarioId, listaId)) {
            return;
        }
        Usuario usuario = grupo.getUsuarios().stream()
                .filter(miembro -> usuarioId.equals(miembro.getUsuarioId()))
                .findFirst()
                .orElseThrow();
        listaAncladaRepository.save(new ListaAnclada(usuario, lista));
    }

    @Override
    public void desanclarLista(Long grupoId, Long listaId, Long usuarioId) {
        comprobarMiembro(grupoId, usuarioId);
        buscarLista(grupoId, listaId);
        listaAncladaRepository.findByUsuarioUsuarioIdAndListaListaId(usuarioId, listaId)
                .ifPresent(listaAncladaRepository::delete);
    }

    /**
     * Próximos eventos primero (el más cercano arriba); después el resto de listas, incluidos los
     * eventos pasados o sin fecha, de la más reciente a la más antigua.
     */
    static Comparator<Lista> ordenDeListas(LocalDate hoy) {
        Comparator<Lista> proximosEventos = Comparator.comparing(
                (Lista lista) -> esProximoEvento(lista, hoy) ? lista.getFechaEvento() : LocalDate.MAX);
        Comparator<Lista> masRecientes = Comparator
                .comparing(Lista::getFechaCreacion, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(Lista::getListaId, Comparator.nullsLast(Comparator.reverseOrder()));
        return proximosEventos.thenComparing(masRecientes);
    }

    private static boolean esProximoEvento(Lista lista, LocalDate hoy) {
        return lista.getTipo() == TipoLista.EVENTO
                && lista.getFechaEvento() != null
                && !lista.getFechaEvento().isBefore(hoy);
    }

    private boolean estaAnclada(Long usuarioId, Long listaId) {
        return listaAncladaRepository.findByUsuarioUsuarioIdAndListaListaId(usuarioId, listaId).isPresent();
    }

    private RecuentoProductos recuentoDe(Long listaId) {
        return productoRepository.contarPorLista(List.of(listaId)).stream()
                .findFirst()
                .orElse(null);
    }

    private Grupo comprobarMiembro(Long grupoId, Long usuarioId) {
        Grupo grupo = grupoRepository.findById(grupoId)
                .orElseThrow(() -> new GrupoNoEncontradoException(grupoId));
        boolean esMiembro = grupo.getUsuarios().stream()
                .anyMatch(miembro -> usuarioId.equals(miembro.getUsuarioId()));
        if (!esMiembro) {
            throw new GrupoNoAutorizadoException("Solo los miembros del grupo pueden ver y gestionar sus listas.");
        }
        return grupo;
    }

    private Lista buscarLista(Long grupoId, Long listaId) {
        return listaRepository.findByListaIdAndGrupoGrupoId(listaId, grupoId)
                .orElseThrow(() -> new ListaNoEncontradaException(listaId));
    }

    private void aplicarDatos(Lista lista, String nombre, ListaRequest request) {
        TipoLista tipo = request.getTipo() == null ? TipoLista.COMPRA : request.getTipo();
        lista.setNombre(nombre);
        lista.setDescripcion(normalizarDescripcion(request.getDescripcion()));
        lista.setTipo(tipo);
        // La fecha solo tiene sentido en los eventos: si una lista deja de serlo, se borra.
        lista.setFechaEvento(tipo == TipoLista.EVENTO ? request.getFechaEvento() : null);
    }

    private String normalizarDescripcion(String descripcion) {
        if (descripcion == null || descripcion.isBlank()) {
            return null;
        }
        return descripcion.trim();
    }

    private ListaResponse mapearLista(Lista lista, RecuentoProductos recuento, boolean anclada) {
        return new ListaResponse(
                lista.getListaId(),
                lista.getGrupo().getGrupoId(),
                lista.getNombre(),
                lista.getDescripcion(),
                lista.getTipo(),
                lista.getFechaEvento(),
                lista.getFechaCreacion(),
                recuento == null ? 0 : recuento.getTotales(),
                recuento == null ? 0 : recuento.getPendientes(),
                anclada
        );
    }
}
