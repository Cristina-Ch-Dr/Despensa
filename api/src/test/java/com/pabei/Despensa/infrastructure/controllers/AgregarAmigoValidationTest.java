package com.pabei.Despensa.infrastructure.controllers;

import com.pabei.Despensa.domain.ports.AgregarAmigoPort;
import com.pabei.Despensa.infrastructure.exceptions.ApiExceptionHandler;
import com.pabei.Despensa.infrastructure.security.UsuarioActualArgumentResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AgregarAmigoValidationTest {

    private final AgregarAmigoPort agregarAmigoPort = mock(AgregarAmigoPort.class);
    private final LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
    private MockMvc mockMvc;

    @BeforeEach
    void configurarMockMvc() {
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new AgregarAmigoController(agregarAmigoPort))
                .setControllerAdvice(new ApiExceptionHandler())
                .setCustomArgumentResolvers(new UsuarioActualArgumentResolver())
                .setValidator(validator)
                .build();

        Jwt jwt = Jwt.withTokenValue("token").header("alg", "HS256").subject("1").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void limpiar() {
        validator.close();
        SecurityContextHolder.clearContext();
    }

    @Test
    void enviarSolicitudConCuerpoVacioDevuelve400YErroresDeCampo() throws Exception {
        mockMvc.perform(post("/api/amigos/solicitudes")
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La petición contiene campos ausentes o inválidos."))
                .andExpect(jsonPath("$.errores.length()").value(1))
                .andExpect(jsonPath("$.errores[0].campo").value("emailDestinatario"));

        verifyNoInteractions(agregarAmigoPort);
    }

    @Test
    void enviarSolicitudConEmailInvalidoDevuelve400() throws Exception {
        mockMvc.perform(post("/api/amigos/solicitudes")
                        .contentType("application/json")
                        .content("""
                                {"emailDestinatario": "no-es-un-email"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("emailDestinatario"));

        verifyNoInteractions(agregarAmigoPort);
    }

    @Test
    void aceptarSolicitudConIdNoPositivoEnRutaDevuelve400() throws Exception {
        mockMvc.perform(post("/api/amigos/solicitudes/0/aceptar"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(agregarAmigoPort);
    }
}
