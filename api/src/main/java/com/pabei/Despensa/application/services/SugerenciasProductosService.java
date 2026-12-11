package com.pabei.Despensa.application.services;

import com.pabei.Despensa.domain.dto.SugerenciaProductoResponse;
import com.pabei.Despensa.domain.exceptions.GrupoNoAutorizadoException;
import com.pabei.Despensa.domain.exceptions.GrupoNoEncontradoException;
import com.pabei.Despensa.domain.exceptions.ListaNoEncontradaException;
import com.pabei.Despensa.domain.model.Grupo;
import com.pabei.Despensa.domain.model.OrigenSugerencia;
import com.pabei.Despensa.domain.model.TextoBusqueda;
import com.pabei.Despensa.domain.ports.SugerenciasProductosPort;
import com.pabei.Despensa.domain.repository.CatalogoProductosRepository;
import com.pabei.Despensa.domain.repository.GrupoRepository;
import com.pabei.Despensa.domain.repository.ListaRepository;
import com.pabei.Despensa.domain.repository.ProductoRepository;
import com.pabei.Despensa.domain.repository.ProductoRepository.NombreUsado;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SugerenciasProductosService implements SugerenciasProductosPort {

    /** Grados de encaje de un nombre con lo escrito: cuanto menor, antes sale. */
    private static final int EMPIEZA_IGUAL = 0;
    private static final int EMPIEZA_UNA_PALABRA = 1;
    private static final int SIN_ENCAJE = Integer.MAX_VALUE;

    private final GrupoRepository grupoRepository;
    private final ListaRepository listaRepository;
    private final ProductoRepository productoRepository;
    private final CatalogoProductosRepository catalogoProductos;

    @Override
    public List<SugerenciaProductoResponse> sugerirProductos(Long grupoId, Long listaId, Long usuarioId, String texto) {
        comprobarMiembro(grupoId, usuarioId);
        comprobarLista(grupoId, listaId);

        String busqueda = normalizar(texto);
        if (busqueda.length() < MIN_CARACTERES) {
            return List.of();
        }

        // Lo ya pendiente en la lista no se sugiere: al elegirlo, la API diría que está repetido.
        Set<String> descartados = new HashSet<>();
        productoRepository.nombresPendientes(listaId).forEach(nombre -> descartados.add(normalizar(nombre)));

        List<SugerenciaProductoResponse> sugerencias = new ArrayList<>();
        Stream.concat(
                        sugerenciasDelHistorial(grupoId, busqueda),
                        sugerenciasDelCatalogo(busqueda))
                .filter(sugerencia -> descartados.add(normalizar(sugerencia.getNombre())))
                .limit(MAX_SUGERENCIAS)
                .forEach(sugerencias::add);
        return sugerencias;
    }

    /**
     * Lo más usado primero y, a igualdad, lo más reciente. Si el grupo ha escrito lo mismo de varias
     * formas ("leche" y "Leche"), se junta en una y se propone tal y como se escribió la última vez.
     */
    private Stream<SugerenciaProductoResponse> sugerenciasDelHistorial(Long grupoId, String busqueda) {
        Map<String, Uso> usos = new LinkedHashMap<>();
        for (NombreUsado usado : productoRepository.nombresUsadosEnGrupo(grupoId)) {
            String clave = normalizar(usado.getNombre());
            int encaje = encaje(clave, busqueda);
            if (encaje == SIN_ENCAJE) {
                continue;
            }
            Uso nuevo = new Uso(usado.getNombre(), encaje, usado.getVeces(), usado.getUltimaVez());
            usos.merge(clave, nuevo, Uso::juntar);
        }
        return usos.values().stream()
                .sorted(Comparator.comparingInt(Uso::encaje)
                        .thenComparing(Comparator.comparingLong(Uso::veces).reversed())
                        .thenComparing(Uso::ultimaVez, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(Uso::nombre, String.CASE_INSENSITIVE_ORDER))
                .map(uso -> new SugerenciaProductoResponse(uso.nombre(), OrigenSugerencia.HISTORIAL));
    }

    /**
     * La base de datos filtra lo que encaja; aquí se ordena: lo que empieza por el texto antes que lo que
     * solo tiene una palabra que empieza por él y, después, por orden alfabético.
     */
    private Stream<SugerenciaProductoResponse> sugerenciasDelCatalogo(String busqueda) {
        Comparator<String> alfabetico = Comparator.comparing(TextoBusqueda::normalizar);
        return catalogoProductos.buscarNombres(escaparLike(busqueda)).stream()
                .sorted(Comparator.<String>comparingInt(nombre -> encaje(normalizar(nombre), busqueda))
                        .thenComparing(alfabetico))
                .map(nombre -> new SugerenciaProductoResponse(nombre, OrigenSugerencia.CATALOGO));
    }

    /**
     * Cómo de bien encaja un nombre con lo escrito, ya normalizados los dos. Solo cuenta si el nombre o
     * alguna de sus palabras empieza por el texto: "sal" encuentra "Sal" y "Pimienta y sal", pero no "Ensalada".
     */
    private static int encaje(String nombre, String busqueda) {
        if (nombre.startsWith(busqueda)) {
            return EMPIEZA_IGUAL;
        }
        return nombre.contains(" " + busqueda) ? EMPIEZA_UNA_PALABRA : SIN_ENCAJE;
    }

    private static String normalizar(String texto) {
        return TextoBusqueda.normalizar(texto);
    }

    /** Para que un "%" o un "_" escritos por el usuario se busquen tal cual y no como comodines de LIKE. */
    private static String escaparLike(String texto) {
        return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private void comprobarMiembro(Long grupoId, Long usuarioId) {
        Grupo grupo = grupoRepository.findById(grupoId)
                .orElseThrow(() -> new GrupoNoEncontradoException(grupoId));
        boolean esMiembro = grupo.getUsuarios().stream()
                .anyMatch(miembro -> usuarioId.equals(miembro.getUsuarioId()));
        if (!esMiembro) {
            throw new GrupoNoAutorizadoException("Solo los miembros del grupo pueden ver y añadir productos a sus listas.");
        }
    }

    private void comprobarLista(Long grupoId, Long listaId) {
        if (listaRepository.findByListaIdAndGrupoGrupoId(listaId, grupoId).isEmpty()) {
            throw new ListaNoEncontradaException(listaId);
        }
    }

    /** Uso de un nombre en el historial del grupo, para poder ordenarlo y juntar las distintas formas de escribirlo. */
    private record Uso(String nombre, int encaje, long veces, LocalDateTime ultimaVez) {
        Uso juntar(Uso otro) {
            boolean otroEsMasReciente = otro.ultimaVez != null
                    && (ultimaVez == null || otro.ultimaVez.isAfter(ultimaVez));
            Uso masReciente = otroEsMasReciente ? otro : this;
            return new Uso(masReciente.nombre, encaje, veces + otro.veces, masReciente.ultimaVez);
        }
    }
}
