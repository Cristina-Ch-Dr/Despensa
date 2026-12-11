package com.pabei.Despensa.infrastructure.controllers;

import com.pabei.Despensa.domain.dto.SugerenciaProductoResponse;
import com.pabei.Despensa.domain.ports.SugerenciasProductosPort;
import com.pabei.Despensa.infrastructure.security.UsuarioActual;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Sugerencias de nombres mientras se apunta un producto en una lista. Solo para los miembros del grupo. */
@RestController
@RequestMapping("/api/grupos/{grupoId}/listas/{listaId}/productos/sugerencias")
@RequiredArgsConstructor
public class SugerenciasProductosController {

    private final SugerenciasProductosPort sugerenciasProductosPort;

    /** Con menos de 2 letras devuelve una lista vacía, no un error: el usuario simplemente aún no ha escrito bastante. */
    @GetMapping
    public List<SugerenciaProductoResponse> sugerirProductos(
            @UsuarioActual Long usuarioId,
            @PathVariable @Positive(message = "El ID del grupo debe ser un número positivo.") Long grupoId,
            @PathVariable @Positive(message = "El ID de la lista debe ser un número positivo.") Long listaId,
            @RequestParam(defaultValue = "")
            @Size(max = 100, message = "El texto a buscar no puede superar los 100 caracteres.") String texto
    ) {
        return sugerenciasProductosPort.sugerirProductos(grupoId, listaId, usuarioId, texto);
    }
}
