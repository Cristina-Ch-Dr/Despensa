package com.pabei.Despensa.domain.repository;

import com.pabei.Despensa.domain.model.Producto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductoRepository extends JpaRepository<Producto, Long> {
    List<Producto> findByListaListaIdOrderByCompradoAscFechaCreacionAsc(Long listaId);
}
