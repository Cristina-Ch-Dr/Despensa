package com.pabei.Despensa.application.services;

import com.pabei.Despensa.domain.dto.ProductoRequest;
import com.pabei.Despensa.domain.dto.ProductoResponse;
import com.pabei.Despensa.domain.dto.UsuarioResponse;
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
import com.pabei.Despensa.domain.ports.ProductosPort;
import com.pabei.Despensa.domain.repository.GrupoRepository;
import com.pabei.Despensa.domain.repository.ListaRepository;
import com.pabei.Despensa.domain.repository.ProductoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class ProductosService implements ProductosPort {

    private final GrupoRepository grupoRepository;
    private final ListaRepository listaRepository;
    private final ProductoRepository productoRepository;

    @Override
    @Transactional(readOnly = true)
    public List<ProductoResponse> listarProductos(Long grupoId, Long listaId, Long usuarioId) {
        comprobarMiembro(grupoId, usuarioId);
        buscarLista(grupoId, listaId);
        return productoRepository.findByListaListaIdOrderByCompradoAscFechaCompraDescFechaCreacionAscProductoIdAsc(listaId).stream()
                .map(this::mapearProducto)
                .toList();
    }

    @Override
    public ProductoResponse anadirProducto(Long grupoId, Long listaId, Long usuarioId, ProductoRequest request) {
        Usuario miembro = comprobarMiembro(grupoId, usuarioId);
        Lista lista = buscarLista(grupoId, listaId);

        String nombre = normalizarNombre(request.getNombre());
        if (productoRepository.existsByListaListaIdAndCompradoFalseAndNombreIgnoreCase(listaId, nombre)) {
            throw new ProductoConflictoException(yaApuntado(nombre));
        }

        Producto producto = new Producto();
        aplicarDatos(producto, nombre, request);
        producto.setCreadoPor(miembro);
        lista.agregarProducto(producto);
        return mapearProducto(productoRepository.save(producto));
    }

    @Override
    public ProductoResponse editarProducto(Long grupoId, Long listaId, Long productoId, Long usuarioId,
                                           ProductoRequest request) {
        comprobarMiembro(grupoId, usuarioId);
        Producto producto = buscarProducto(grupoId, listaId, productoId);

        String nombre = normalizarNombre(request.getNombre());
        // Lo comprado puede repetir nombre: solo choca si este sigue pendiente y ya hay otro igual por comprar.
        if (!producto.isComprado() && hayOtroPendienteIgual(listaId, nombre, productoId)) {
            throw new ProductoConflictoException(yaApuntado(nombre));
        }
        aplicarDatos(producto, nombre, request);
        return mapearProducto(producto);
    }

    @Override
    public ProductoResponse marcarComprado(Long grupoId, Long listaId, Long productoId, Long usuarioId) {
        Usuario miembro = comprobarMiembro(grupoId, usuarioId);
        Producto producto = buscarProducto(grupoId, listaId, productoId);
        // Marcarlo dos veces (dos personas a la vez, o un doble toque) no cambia quién lo compró.
        if (!producto.isComprado()) {
            producto.marcarComprado(miembro);
        }
        return mapearProducto(producto);
    }

    @Override
    public ProductoResponse desmarcarComprado(Long grupoId, Long listaId, Long productoId, Long usuarioId) {
        comprobarMiembro(grupoId, usuarioId);
        Producto producto = buscarProducto(grupoId, listaId, productoId);
        if (producto.isComprado()) {
            if (hayOtroPendienteIgual(listaId, producto.getNombre(), productoId)) {
                throw new ProductoConflictoException("\"" + producto.getNombre()
                        + "\" ya vuelve a estar apuntado en esta lista.");
            }
            producto.desmarcarComprado();
        }
        return mapearProducto(producto);
    }

    @Override
    public void quitarProducto(Long grupoId, Long listaId, Long productoId, Long usuarioId) {
        comprobarMiembro(grupoId, usuarioId);
        Producto producto = buscarProducto(grupoId, listaId, productoId);
        // Se quita desde la lista (orphanRemoval) para que la colección de la lista no lo vuelva a guardar.
        producto.getLista().quitarProducto(producto);
    }

    @Override
    public void vaciarComprados(Long grupoId, Long listaId, Long usuarioId) {
        comprobarMiembro(grupoId, usuarioId);
        buscarLista(grupoId, listaId);
        productoRepository.borrarComprados(listaId);
    }

    /** Devuelve el propio miembro, que es quien queda como autor de lo que añada. */
    private Usuario comprobarMiembro(Long grupoId, Long usuarioId) {
        Grupo grupo = grupoRepository.findById(grupoId)
                .orElseThrow(() -> new GrupoNoEncontradoException(grupoId));
        return grupo.getUsuarios().stream()
                .filter(miembro -> usuarioId.equals(miembro.getUsuarioId()))
                .findFirst()
                .orElseThrow(() -> new GrupoNoAutorizadoException(
                        "Solo los miembros del grupo pueden ver y gestionar los productos de sus listas."));
    }

    private Lista buscarLista(Long grupoId, Long listaId) {
        return listaRepository.findByListaIdAndGrupoGrupoId(listaId, grupoId)
                .orElseThrow(() -> new ListaNoEncontradaException(listaId));
    }

    /** El producto tiene que estar en esa lista y la lista en ese grupo: si no, es un 404. */
    private Producto buscarProducto(Long grupoId, Long listaId, Long productoId) {
        buscarLista(grupoId, listaId);
        return productoRepository.findByProductoIdAndListaListaId(productoId, listaId)
                .orElseThrow(() -> new ProductoNoEncontradoException(productoId));
    }

    private boolean hayOtroPendienteIgual(Long listaId, String nombre, Long productoId) {
        return productoRepository.existsByListaListaIdAndCompradoFalseAndNombreIgnoreCaseAndProductoIdNot(
                listaId, nombre, productoId);
    }

    /** Lo que se escribe en el formulario, tanto al añadir como al editar. */
    private static void aplicarDatos(Producto producto, String nombre, ProductoRequest request) {
        producto.setNombre(nombre);
        producto.setCantidad(request.getCantidad());
        // Sin cantidad la unidad no dice nada; con cantidad y sin unidad, se cuentan unidades.
        producto.setUnidad(request.getCantidad() == null ? null
                : request.getUnidad() == null ? UnidadMedida.UNIDADES : request.getUnidad());
        producto.setNota(normalizarTexto(request.getNota()));
    }

    private static String yaApuntado(String nombre) {
        return "\"" + nombre + "\" ya está apuntado en esta lista.";
    }

    /** Sin espacios de más, para que " Leche  entera " y "Leche entera" sean el mismo producto. */
    private static String normalizarNombre(String nombre) {
        return nombre.trim().replaceAll("\\s+", " ");
    }

    private static String normalizarTexto(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        return texto.trim();
    }

    private ProductoResponse mapearProducto(Producto producto) {
        return new ProductoResponse(
                producto.getProductoId(),
                producto.getLista().getListaId(),
                producto.getNombre(),
                cantidadSinCeros(producto.getCantidad()),
                producto.getUnidad(),
                producto.getNota(),
                producto.isComprado(),
                mapearUsuario(producto.getCreadoPor()),
                mapearUsuario(producto.getCompradoPor()),
                producto.getFechaCreacion(),
                producto.getFechaCompra()
        );
    }

    /** La columna guarda 3 decimales: 2 sale como 2 y no como 2.000 (ni como 2E+0). */
    private static BigDecimal cantidadSinCeros(BigDecimal cantidad) {
        if (cantidad == null) {
            return null;
        }
        BigDecimal sinCeros = cantidad.stripTrailingZeros();
        return sinCeros.scale() < 0 ? sinCeros.setScale(0) : sinCeros;
    }

    private static UsuarioResponse mapearUsuario(Usuario usuario) {
        if (usuario == null) {
            return null;
        }
        return new UsuarioResponse(usuario.getUsuarioId(), usuario.getNombre(), usuario.getApellidos(), usuario.getEmail());
    }
}
