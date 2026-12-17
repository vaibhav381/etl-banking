package com.example.banking.auth.service;

import com.example.banking.auth.api.AuthController.TokenResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

@Service
public class TokenService {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final String issuer;
    private final long ttlSeconds;

    public TokenService(JdbcTemplate jdbc, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder,
                        @Value("${banking.auth.issuer:http://auth-service:8103}") String issuer,
                        @Value("${banking.auth.access-token-ttl-seconds:900}") long ttlSeconds) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.issuer = issuer;
        this.ttlSeconds = ttlSeconds;
    }

    public TokenResponse authenticate(String username, String password) {
        var users = jdbc.query(
                "SELECT password_hash, role_name, enabled FROM auth_user WHERE username = ?",
                (rs, row) -> new User(rs.getString("password_hash"), rs.getString("role_name"), rs.getBoolean("enabled")),
                username);
        if (users.isEmpty() || !users.getFirst().enabled()
                || !passwordEncoder.matches(password, users.getFirst().passwordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }

        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(username)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(ttlSeconds))
                .claim("roles", List.of(users.getFirst().role()))
                .audience(List.of("banking-api"))
                .build();
        var header = JwsHeader.with(SignatureAlgorithm.RS256).keyId("banking-auth-rsa-1").build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new TokenResponse(token, "Bearer", ttlSeconds);
    }

    private record User(String passwordHash, String role, boolean enabled) {}
}
