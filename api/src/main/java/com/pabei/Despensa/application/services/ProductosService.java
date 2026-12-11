package com.pabei.Despensa.application.services;

import com.pabei.Despensa.domain.dto.ProductoRequest;
import com.pabei.Despensa.domain.dto.ProductoResponse;
import com.pabei.Despensa.domain.dto.UsuarioResponse;
import com.pabei.Despensa.domain.exceptions.GrupoNoAutorizadoException;
import com.pabei.Despensa.domain.exceptions.GrupoNoEncontradoException;
import com.pabei.Despensa.domain.exceptions.ListaNoEncontradaException;
import com.pabei.Despensa.domain.exceptions.ProductoConflictoException;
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
        return productoRepository.findByListaListaIdOrderByCompradoAscFechaCreacionAsc(listaId).stream()
                .map(this::mapearProducto)
                .toList();
    }

    @Override
    public ProductoResponse anadirProducto(Long grupoId, Long listaId, Long usuarioId, ProductoRequest request) {
        Usuario miembro = comprobarMiembro(grupoId, usuarioId);
        Lista lista = buscarLista(grupoId, listaId);

        String nombre = normalizarNombre(request.getNombre());
        if (productoRepository.existsByListaListaIdAndCompradoFalseAndNombreIgnoreCase(listaId, nombre)) {
            throw new ProductoConflictoException("\"" + nombre + "\" ya está apuntado en esta lista.");
        }

        Producto producto = new Producto();
        producto.setNombre(nombre);
        producto.setCantidad(request.getCantidad());
        // Sin cantidad la unidad no dice nada; con cantidad y sin unidad, se cuentan unidades.
        if (request.getCantidad() != null) {
            producto.setUnidad(request.getUnidad() == null ? UnidadMedida.UNIDADES : request.getUnidad());
        }
        producto.setNota(normalizarTexto(request.getNota()));
        producto.setCreadoPor(miembro);
        lista.agregarProducto(producto);
        return mapearProducto(productoRepository.save(producto));
    }

    /** Devuelve el propio miembro, que es quien queda como autor de lo que añada. */
    private Usuario comprobarMiembro(Long grupoId, Long usuarioId) {
        Grupo grupo = grupoRepository.findById(grupoId)
                .orElseThrow(() -> new GrupoNoEncontradoException(grupoId));
        return grupo.getUsuarios().stream()
                .filter(miembro -> usuarioId.equals(miembro.getUsuarioId()))
                .findFirst()
                .orElseThrow(() -> new GrupoNoAutorizadoException(
                        "Solo los miembros del grupo pueden ver y añadir productos a sus listas."));
    }

    private Lista buscarLista(Long grupoId, Long listaId) {
        return listaRepository.findByListaIdAndGrupoGrupoId(listaId, grupoId)
                .orElseThrow(() -> new ListaNoEncontradaException(listaId));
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
