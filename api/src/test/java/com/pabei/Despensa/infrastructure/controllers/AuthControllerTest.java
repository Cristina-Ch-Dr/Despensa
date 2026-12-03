package com.pabei.Despensa.infrastructure.controllers;

import com.pabei.Despensa.domain.dto.AuthResponse;
import com.pabei.Despensa.domain.dto.LoginRequest;
import com.pabei.Despensa.domain.dto.RegistroRequest;
import com.pabei.Despensa.domain.dto.UsuarioResponse;
import com.pabei.Despensa.domain.ports.LoginPort;
import com.pabei.Despensa.domain.ports.RegistroPort;
import com.pabei.Despensa.infrastructure.security.JwtTokenService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class AuthControllerTest {

    @Mock
    private RegistroPort registroPort;

    @Mock
    private LoginPort loginPort;

    @Mock
    private JwtTokenService jwtTokenService;

    @InjectMocks
    private AuthController authController;

    @Test
    void registerRegistraUsuarioYDevuelveTokenConEstadoCreated() {
        // Given
        RegistroRequest request = new RegistroRequest(
                "Ana", "Garcia", "ana@example.com", "password"
        );
        UsuarioResponse usuarioResponse = new UsuarioResponse(
                7L, "Ana", "Garcia", "ana@example.com"
        );
        AuthResponse authResponse = new AuthResponse("jwt", Instant.parse("2027-01-01T00:00:00Z"), usuarioResponse);
        when(registroPort.registrar(request)).thenReturn(usuarioResponse);
        when(jwtTokenService.emitirToken(usuarioResponse)).thenReturn(authResponse);

        // When
        ResponseEntity<AuthResponse> response = authController.register(request);

        // Then
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals(authResponse, response.getBody());
        verify(registroPort).registrar(request);
        verifyNoMoreInteractions(registroPort);
        verifyNoInteractions(loginPort);
    }

    @Test
    void loginAutenticaUsuarioYDevuelveTokenConEstadoOk() {
        // Given
        LoginRequest request = new LoginRequest("ana@example.com", "password");
        UsuarioResponse usuarioResponse = new UsuarioResponse(
                7L, "Ana", "Garcia", "ana@example.com"
        );
        AuthResponse authResponse = new AuthResponse("jwt", Instant.parse("2027-01-01T00:00:00Z"), usuarioResponse);
        when(loginPort.login(request)).thenReturn(usuarioResponse);
        when(jwtTokenService.emitirToken(usuarioResponse)).thenReturn(authResponse);

        // When
        ResponseEntity<AuthResponse> response = authController.login(request);

        // Then
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(authResponse, response.getBody());
        verify(loginPort).login(request);
        verifyNoMoreInteractions(loginPort);
        verifyNoInteractions(registroPort);
    }
}
