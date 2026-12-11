package com.aiinterview.copilot.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final JwtParser parser;

    public JwtService(@Value("${jwt.secret}") String secret) {
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(secret);
        } catch (IllegalArgumentException ex) {
            throw invalidSecret();
        }
        if (decoded.length < 32) {
            throw invalidSecret();
        }
        signingKey = Keys.hmacShaKeyFor(decoded);
        parser = Jwts.parser().verifyWith(signingKey).build();
    }

    private IllegalArgumentException invalidSecret() {
        return new IllegalArgumentException("JWT_SECRET must be Base64 encoding of at least 32 random bytes");
    }

    public String generateToken(String userId) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(userId)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(86_400)))
                .signWith(signingKey)
                .compact();
    }

    public String extractUserId(String token) {
        Claims claims = parser.parseSignedClaims(token).getPayload();
        String subject = claims.getSubject();
        if (subject == null || subject.isBlank() || claims.getExpiration() == null) {
            throw new MalformedJwtException("Required token claims are missing");
        }
        return subject;
    }
}
