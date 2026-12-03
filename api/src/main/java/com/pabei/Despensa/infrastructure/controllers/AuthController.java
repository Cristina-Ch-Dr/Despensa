package com.pabei.Despensa.infrastructure.controllers;

import com.pabei.Despensa.domain.dto.AuthResponse;
import com.pabei.Despensa.domain.dto.LoginRequest;
import com.pabei.Despensa.domain.dto.RegistroRequest;
import com.pabei.Despensa.domain.ports.LoginPort;
import com.pabei.Despensa.domain.ports.RegistroPort;
import com.pabei.Despensa.infrastructure.security.JwtTokenService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final RegistroPort registroPort;
    private final LoginPort loginPort;
    private final JwtTokenService jwtTokenService;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegistroRequest request) {
        AuthResponse response = jwtTokenService.emitirToken(registroPort.registrar(request));
        return ResponseEntity.status(201).body(response);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthResponse response = jwtTokenService.emitirToken(loginPort.login(request));
        return ResponseEntity.ok(response);
    }
}
