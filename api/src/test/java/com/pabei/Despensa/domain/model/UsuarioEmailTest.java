package com.pabei.Despensa.domain.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class UsuarioEmailTest {

    @Test
    void normalizarEmailQuitaEspaciosYPasaAMinusculas() {
        assertEquals("ana@example.com", Usuario.normalizarEmail("  Ana@EXAMPLE.com "));
    }

    @Test
    void normalizarEmailNoUsaLasReglasDelIdiomaDelSistema() {
        // Con un Locale turco, "I".toLowerCase() daría una "ı" sin punto.
        assertEquals("ilia@example.com", Usuario.normalizarEmail("ILIA@example.com"));
    }

    @Test
    void normalizarEmailNuloDevuelveNulo() {
        assertNull(Usuario.normalizarEmail(null));
    }

    @Test
    void setEmailGuardaSiempreElEmailNormalizado() {
        Usuario usuario = new Usuario();

        usuario.setEmail(" Bea@Example.COM");

        assertEquals("bea@example.com", usuario.getEmail());
    }
}
