package com.pabei.Despensa.infrastructure.catalogo;

import com.pabei.Despensa.domain.model.ProductoCatalogo;
import com.pabei.Despensa.domain.repository.CatalogoProductosRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CargaCatalogoProductosTest {

    @Mock
    private CatalogoProductosJson catalogoJson;

    @Mock
    private CatalogoProductosRepository catalogoRepository;

    @InjectMocks
    private CargaCatalogoProductos carga;

    @Captor
    private ArgumentCaptor<List<ProductoCatalogo>> guardados;

    @Test
    void soloAnadeLoQueFaltaSinRepetirNiDistinguirTildes() {
        when(catalogoRepository.nombresNormalizados()).thenReturn(Set.of("platanos"));
        when(catalogoJson.leer()).thenReturn(List.of(
                new ProductoCatalogo("Plátanos", "Frutas"),
                new ProductoCatalogo("Peras", "Frutas"),
                new ProductoCatalogo("PERAS", "Otros"),
                new ProductoCatalogo("Sal", "Despensa")));

        carga.run(null);

        verify(catalogoRepository).saveAll(guardados.capture());
        assertEquals(List.of("Peras", "Sal"), guardados.getValue().stream().map(ProductoCatalogo::getNombre).toList());
    }

    @Test
    void siYaEstaTodoNoGuardaNada() {
        when(catalogoRepository.nombresNormalizados()).thenReturn(Set.of("sal"));
        when(catalogoJson.leer()).thenReturn(List.of(new ProductoCatalogo("Sal", "Despensa")));

        carga.run(null);

        verify(catalogoRepository, never()).saveAll(any());
    }
}
