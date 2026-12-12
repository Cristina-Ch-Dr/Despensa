package com.pabei.Despensa.domain.repository;

import com.pabei.Despensa.domain.model.Producto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface ProductoRepository extends JpaRepository<Producto, Long> {
    List<Producto> findByListaListaIdOrderByCompradoAscFechaCreacionAsc(Long listaId);

    /** Si ya hay en la lista un producto con ese nombre que aún no se ha comprado. */
    boolean existsByListaListaIdAndCompradoFalseAndNombreIgnoreCase(Long listaId, String nombre);

    /** Recuento de productos de cada lista. Las listas sin productos no aparecen en el resultado. */
    interface RecuentoProductos {
        Long getListaId();

        long getTotales();

        long getPendientes();
    }

    /** Cuenta los productos de varias listas en una sola consulta, sin cargarlos. */
    @Query("""
            select p.lista.listaId as listaId,
                   count(p) as totales,
                   sum(case when p.comprado = false then 1 else 0 end) as pendientes
            from Producto p
            where p.lista.listaId in :listasIds
            group by p.lista.listaId
            """)
    List<RecuentoProductos> contarPorLista(@Param("listasIds") Collection<Long> listasIds);

    /** Un nombre que el grupo ha apuntado alguna vez, cuántas veces y cuándo fue la última. */
    interface NombreUsado {
        String getNombre();

        long getVeces();

        LocalDateTime getUltimaVez();
    }

    /** Los nombres de producto apuntados en cualquier lista del grupo, con lo que se han usado. */
    @Query("""
            select p.nombre as nombre, count(p) as veces, max(p.fechaCreacion) as ultimaVez
            from Producto p
            where p.lista.grupo.grupoId = :grupoId
            group by p.nombre
            """)
    List<NombreUsado> nombresUsadosEnGrupo(@Param("grupoId") Long grupoId);

    /** Los nombres de lo que sigue por comprar en la lista. */
    @Query("select p.nombre from Producto p where p.lista.listaId = :listaId and p.comprado = false")
    List<String> nombresPendientes(@Param("listaId") Long listaId);

    /** Cuándo se apuntó y cuándo se compró por última vez algo de cada lista. */
    interface ActividadLista {
        Long getListaId();

        LocalDateTime getUltimoAnadido();

        LocalDateTime getUltimaCompra();
    }

    /** La actividad de varias listas en una sola consulta. Las listas sin productos no aparecen. */
    @Query("""
            select p.lista.listaId as listaId,
                   max(p.fechaCreacion) as ultimoAnadido,
                   max(p.fechaCompra) as ultimaCompra
            from Producto p
            where p.lista.listaId in :listasIds
            group by p.lista.listaId
            """)
    List<ActividadLista> actividadPorLista(@Param("listasIds") Collection<Long> listasIds);

    /** Lo que queda por comprar en esas listas, de lo más antiguo a lo más nuevo. */
    @Query("""
            select p from Producto p
            where p.lista.listaId in :listasIds and p.comprado = false
            order by p.fechaCreacion asc, p.productoId asc
            """)
    List<Producto> pendientesDeListas(@Param("listasIds") Collection<Long> listasIds);
}
