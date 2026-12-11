package com.pabei.Despensa.domain.repository;

import com.pabei.Despensa.domain.model.Producto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
}
