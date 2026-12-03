package com.pabei.Despensa.infrastructure.controllers;

import com.pabei.Despensa.domain.ports.LoginPort;
import com.pabei.Despensa.domain.ports.RegistroPort;
import com.pabei.Despensa.infrastructure.exceptions.ApiExceptionHandler;
import com.pabei.Despensa.infrastructure.security.JwtTokenService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthValidationTest {

    private final RegistroPort registroPort = mock(RegistroPort.class);
    private final LoginPort loginPort = mock(LoginPort.class);
    private final JwtTokenService jwtTokenService = mock(JwtTokenService.class);
    private final LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
    private MockMvc mockMvc;

    @BeforeEach
    void configurarMockMvc() {
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(registroPort, loginPort, jwtTokenService))
                .setControllerAdvice(new ApiExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @AfterEach
    void cerrarValidador() {
        validator.close();
    }

    @Test
    void loginConCuerpoVacioDevuelve400YNoConsultaCredenciales() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.length()").value(2));

        verifyNoInteractions(loginPort, jwtTokenService);
    }

    @Test
    void registroConDatosInvalidosDevuelve400ConCadaCampo() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content("""
                                {"nombre": "A", "apellidos": "", "email": "no-es-email", "password": "solotexto"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[*].campo").value(hasItem("nombre")))
                .andExpect(jsonPath("$.errores[*].campo").value(hasItem("apellidos")))
                .andExpect(jsonPath("$.errores[*].campo").value(hasItem("email")))
                .andExpect(jsonPath("$.errores[*].mensaje")
                        .value(hasItem("La contraseña debe contener al menos una letra y un número.")));

        verifyNoInteractions(registroPort, jwtTokenService);
    }

    @Test
    void registroConContrasenaDemasiadoLargaDevuelve400() throws Exception {
        String password = "a1".repeat(37);
        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content("""
                                {"nombre": "Ana", "apellidos": "García", "email": "ana@example.com", "password": "%s"}
                                """.formatted(password)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("password"));

        verifyNoInteractions(registroPort);
    }
}
