package com.pabei.Despensa.infrastructure.security;

import com.pabei.Despensa.domain.dto.AuthResponse;
import com.pabei.Despensa.domain.dto.UsuarioResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;

/**
 * Emite los JWT de sesión. El {@code sub} del token es el ID del usuario: es lo único en lo que
 * confía la API para saber quién hace cada petición.
 */
@Service
@RequiredArgsConstructor
public class JwtTokenService {

    static final String CLAIM_EMAIL = "email";

    private final JwtEncoder jwtEncoder;
    private final JwtProperties jwtProperties;
    private final Clock clock;

    public AuthResponse emitirToken(UsuarioResponse usuario) {
        Instant ahora = clock.instant();
        Instant expiraEn = ahora.plus(jwtProperties.expiration());

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(jwtProperties.issuer())
                .subject(usuario.getUsuarioId().toString())
                .issuedAt(ahora)
                .expiresAt(expiraEn)
                .claim(CLAIM_EMAIL, usuario.getEmail())
                .build();
        JwsHeader cabecera = JwsHeader.with(MacAlgorithm.HS256).build();

        String token = jwtEncoder.encode(JwtEncoderParameters.from(cabecera, claims)).getTokenValue();
        return new AuthResponse(token, expiraEn, usuario);
    }
}
