package com.pabei.Despensa.infrastructure.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.pabei.Despensa.domain.dto.AuthResponse;
import com.pabei.Despensa.domain.dto.UsuarioResponse;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtTokenServiceTest {

    private static final String SECRETO = "clave-de-tests-solo-para-tests-0123456789abcdef";
    private static final SecretKey CLAVE =
            new SecretKeySpec(SECRETO.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    private static final UsuarioResponse USUARIO =
            new UsuarioResponse(7L, "Ana", "Garcia", "ana@example.com");

    private final JwtProperties properties = new JwtProperties(SECRETO, Duration.ofDays(30), "despensa");

    @Test
    void emiteTokenConElUsuarioComoSubjectYCaducidadConfigurada() {
        Instant ahora = Instant.now();
        AuthResponse respuesta = servicio(Clock.fixed(ahora, ZoneOffset.UTC)).emitirToken(USUARIO);

        Jwt jwt = decoder().decode(respuesta.getToken());

        assertEquals("7", jwt.getSubject());
        assertEquals("ana@example.com", jwt.getClaimAsString(JwtTokenService.CLAIM_EMAIL));
        assertEquals("despensa", jwt.getClaimAsString("iss"));
        assertEquals(ahora.plus(Duration.ofDays(30)).getEpochSecond(), jwt.getExpiresAt().getEpochSecond());
        assertEquals(jwt.getExpiresAt(), respuesta.getExpiraEn().truncatedTo(ChronoUnit.SECONDS));
        assertEquals(USUARIO, respuesta.getUsuario());
    }

    @Test
    void unTokenCaducadoSeRechaza() {
        Clock haceUnAnio = Clock.fixed(Instant.now().minus(Duration.ofDays(365)), ZoneOffset.UTC);
        String token = servicio(haceUnAnio).emitirToken(USUARIO).getToken();

        assertThrows(JwtException.class, () -> decoder().decode(token));
    }

    @Test
    void unTokenFirmadoConOtraClaveSeRechaza() {
        JwtProperties otraClave = new JwtProperties(
                "otra-clave-distinta-de-la-buena-0123456789abcdef", Duration.ofDays(30), "despensa"
        );
        SecretKey clave = new SecretKeySpec(otraClave.secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        String token = new JwtTokenService(
                new NimbusJwtEncoder(new ImmutableSecret<>(clave)), otraClave, Clock.systemUTC()
        ).emitirToken(USUARIO).getToken();

        assertThrows(JwtException.class, () -> decoder().decode(token));
    }

    private JwtTokenService servicio(Clock clock) {
        return new JwtTokenService(new NimbusJwtEncoder(new ImmutableSecret<>(CLAVE)), properties, clock);
    }

    private NimbusJwtDecoder decoder() {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(CLAVE).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer("despensa"));
        return decoder;
    }
}
