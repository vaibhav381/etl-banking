package com.example.banking.auth.config;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;

@Configuration
public class JwtKeyConfig {
    @Bean
    RSAKey rsaKey(@Value("${banking.auth.key-directory:/var/lib/banking-auth/keys}") String directory) throws Exception {
        Path dir = Path.of(directory);
        Files.createDirectories(dir);
        Path privateFile = dir.resolve("jwt-private.pk8");
        Path publicFile = dir.resolve("jwt-public.der");

        if (Files.notExists(privateFile) || Files.notExists(publicFile)) {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair pair = generator.generateKeyPair();
            Files.write(privateFile, pair.getPrivate().getEncoded());
            Files.write(publicFile, pair.getPublic().getEncoded());
        }

        var keyFactory = java.security.KeyFactory.getInstance("RSA");
        var privateKey = (RSAPrivateKey) keyFactory.generatePrivate(
                new java.security.spec.PKCS8EncodedKeySpec(Files.readAllBytes(privateFile)));
        var publicKey = (RSAPublicKey) keyFactory.generatePublic(
                new java.security.spec.X509EncodedKeySpec(Files.readAllBytes(publicFile)));
        return new RSAKey.Builder(publicKey).privateKey(privateKey).keyID("banking-auth-rsa-1").build();
    }

    @Bean
    JwtEncoder jwtEncoder(RSAKey rsaKey) {
        JWKSource<SecurityContext> source = new ImmutableJWKSet<>(new JWKSet(rsaKey));
        return new NimbusJwtEncoder(source);
    }
}
