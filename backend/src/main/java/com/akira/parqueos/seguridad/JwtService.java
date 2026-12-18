package com.akira.parqueos.seguridad;

import com.akira.parqueos.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import javax.crypto.SecretKey;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** Emisión y validación de tokens de acceso JWT (HS256). */
@Slf4j
@Service
public class JwtService {

    private static final String ISSUER = "akira-parqueos";
    private static final String CLAIM_SESION = "sid";
    private static final String CLAIM_USERNAME = "usr";

    private final SecretKey key;
    private final Duration accessTtl;

    public JwtService(AppProperties props) {
        String secret = props.jwt().secret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("Debe configurar JWT_SECRET (mínimo 32 bytes en Base64)");
        }
        byte[] bytes = Decoders.BASE64.decode(secret);
        if (bytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET debe tener al menos 256 bits (32 bytes)");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.accessTtl = Duration.ofMinutes(props.jwt().accessTokenMinutes());
    }

    public String generarAccessToken(Long usuarioId, String username, Long sesionId) {
        Instant ahora = Instant.now();
        return Jwts.builder()
                .issuer(ISSUER)
                .subject(usuarioId.toString())
                .claim(CLAIM_USERNAME, username)
                .claim(CLAIM_SESION, sesionId)
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(ahora.plus(accessTtl)))
                .signWith(key)
                .compact();
    }

    public long accessTokenSegundos() {
        return accessTtl.toSeconds();
    }

    /** Valida firma, emisor y expiración. Vacío si el token no es válido. */
    public Optional<TokenAcceso> validar(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .requireIssuer(ISSUER)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return Optional.of(new TokenAcceso(
                    Long.valueOf(claims.getSubject()),
                    claims.get(CLAIM_USERNAME, String.class),
                    claims.get(CLAIM_SESION, Long.class)));
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("Token JWT inválido: {}", e.getMessage());
            return Optional.empty();
        }
    }

    public record TokenAcceso(Long usuarioId, String username, Long sesionId) {
    }
}
