package com.pabei.Despensa.infrastructure.controllers;

import com.pabei.Despensa.domain.dto.ListaInicioResponse;
import com.pabei.Despensa.domain.ports.InicioPort;
import com.pabei.Despensa.infrastructure.security.UsuarioActual;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Pantalla de inicio: las listas que el usuario tiene más a mano, de todos sus grupos. */
@RestController
@RequestMapping("/api/inicio")
@RequiredArgsConstructor
public class InicioController {

    private final InicioPort inicioPort;

    @GetMapping("/listas")
    public List<ListaInicioResponse> listasDelInicio(@UsuarioActual Long usuarioId) {
        return inicioPort.listasDelInicio(usuarioId);
    }
}
