package com.pabei.Despensa.application.services;

import com.pabei.Despensa.domain.dto.ListaInicioResponse;
import com.pabei.Despensa.domain.dto.ProductoVistaPreviaResponse;
import com.pabei.Despensa.domain.model.Lista;
import com.pabei.Despensa.domain.model.Producto;
import com.pabei.Despensa.domain.ports.InicioPort;
import com.pabei.Despensa.domain.repository.ListaAncladaRepository;
import com.pabei.Despensa.domain.repository.ListaAncladaRepository.Anclaje;
import com.pabei.Despensa.domain.repository.ListaRepository;
import com.pabei.Despensa.domain.repository.ProductoRepository;
import com.pabei.Despensa.domain.repository.ProductoRepository.ActividadLista;
import com.pabei.Despensa.domain.repository.ProductoRepository.RecuentoProductos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InicioService implements InicioPort {

    private final ListaRepository listaRepository;
    private final ListaAncladaRepository listaAncladaRepository;
    private final ProductoRepository productoRepository;

    @Override
    public List<ListaInicioResponse> listasDelInicio(Long usuarioId) {
        List<Lista> listas = listaRepository.findListasDelUsuario(usuarioId);
        if (listas.isEmpty()) {
            return List.of();
        }
        List<Long> todasIds = listas.stream().map(Lista::getListaId).toList();

        // Un anclaje de una lista de un grupo del que ya no es miembro no cuenta: solo valen los de sus listas.
        Map<Long, LocalDateTime> ancladas = listaAncladaRepository.anclajesDelUsuario(usuarioId).stream()
                .filter(anclaje -> todasIds.contains(anclaje.getListaId()))
                .collect(Collectors.toMap(Anclaje::getListaId, Anclaje::getFechaAnclado));
        Map<Long, LocalDateTime> actividad = ultimaActividad(listas);

        Stream<Lista> primeroAncladas = listas.stream()
                .filter(lista -> ancladas.containsKey(lista.getListaId()))
                .sorted(Comparator.comparing((Lista lista) -> ancladas.get(lista.getListaId())).reversed()
                        .thenComparing(Lista::getListaId, Comparator.reverseOrder()));
        Stream<Lista> despuesRecientes = listas.stream()
                .filter(lista -> !ancladas.containsKey(lista.getListaId()))
                .sorted(Comparator.comparing((Lista lista) -> actividad.get(lista.getListaId())).reversed()
                        .thenComparing(Lista::getListaId, Comparator.reverseOrder()))
                .limit(MAX_RECIENTES);
        List<Lista> elegidas = Stream.concat(primeroAncladas, despuesRecientes).toList();

        List<Long> elegidasIds = elegidas.stream().map(Lista::getListaId).toList();
        Map<Long, RecuentoProductos> recuentos = productoRepository.contarPorLista(elegidasIds).stream()
                .collect(Collectors.toMap(RecuentoProductos::getListaId, Function.identity()));
        Map<Long, List<ProductoVistaPreviaResponse>> vistasPrevias = vistasPrevias(elegidasIds);

        return elegidas.stream()
                .map(lista -> mapear(
                        lista,
                        recuentos.get(lista.getListaId()),
                        ancladas.containsKey(lista.getListaId()),
                        vistasPrevias.getOrDefault(lista.getListaId(), List.of())))
                .toList();
    }

    /** Lo último que pasó en cada lista: que se creara, que se apuntara algo o que se comprara algo. */
    private Map<Long, LocalDateTime> ultimaActividad(List<Lista> listas) {
        Map<Long, ActividadLista> porLista = productoRepository
                .actividadPorLista(listas.stream().map(Lista::getListaId).toList()).stream()
                .collect(Collectors.toMap(ActividadLista::getListaId, Function.identity()));

        Map<Long, LocalDateTime> actividad = new HashMap<>();
        for (Lista lista : listas) {
            ActividadLista productos = porLista.get(lista.getListaId());
            LocalDateTime ultima = Stream.of(
                            lista.getFechaCreacion(),
                            productos == null ? null : productos.getUltimoAnadido(),
                            productos == null ? null : productos.getUltimaCompra())
                    .filter(Objects::nonNull)
                    .max(Comparator.naturalOrder())
                    .orElse(LocalDateTime.MIN);
            actividad.put(lista.getListaId(), ultima);
        }
        return actividad;
    }

    private Map<Long, List<ProductoVistaPreviaResponse>> vistasPrevias(List<Long> listasIds) {
        Map<Long, List<ProductoVistaPreviaResponse>> vistas = new HashMap<>();
        if (listasIds.isEmpty()) {
            return vistas;
        }
        for (Producto producto : productoRepository.pendientesDeListas(listasIds)) {
            List<ProductoVistaPreviaResponse> vista = vistas.computeIfAbsent(
                    producto.getLista().getListaId(), id -> new ArrayList<>());
            if (vista.size() < MAX_VISTA_PREVIA) {
                vista.add(new ProductoVistaPreviaResponse(
                        producto.getProductoId(), producto.getNombre(), producto.getCantidad(), producto.getUnidad()));
            }
        }
        return vistas;
    }

    private ListaInicioResponse mapear(
            Lista lista, RecuentoProductos recuento, boolean anclada, List<ProductoVistaPreviaResponse> vistaPrevia) {
        return new ListaInicioResponse(
                lista.getListaId(),
                lista.getGrupo().getGrupoId(),
                lista.getGrupo().getNombre(),
                lista.getNombre(),
                lista.getTipo(),
                lista.getFechaEvento(),
                recuento == null ? 0 : recuento.getTotales(),
                recuento == null ? 0 : recuento.getPendientes(),
                anclada,
                vistaPrevia
        );
    }
}
