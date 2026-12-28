package com.smartclinic.scheduling;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.smartclinic.common.security.JwksConfig;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** How every service except identity checks a login. */
class PublicKeyTest {

    private HttpServer identity;
    private RSAKey key;

    @BeforeEach
    void startIdentity() throws Exception {
        key = new RSAKeyGenerator(2048).keyIDFromThumbprint(true).generate();
        byte[] publicKeys = new JWKSet(key).toString(true).getBytes();
        identity = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        identity.createContext("/oauth2/jwks", exchange -> {
            exchange.sendResponseHeaders(200, publicKeys.length);
            exchange.getResponseBody().write(publicKeys);
            exchange.close();
        });
        identity.start();
    }

    @AfterEach
    void stopIdentity() {
        identity.stop(0);
    }

    @Test
    void loginsStayValidWhenIdentityGoesDown() {
        withDecoder(decoder -> {
            assertThat(decoder.decode(token("smart-clinic", 60)).getSubject()).isEqualTo("user");
            identity.stop(0);
            assertThat(decoder.decode(token("smart-clinic", 60)).getSubject()).isEqualTo("user");
        });
    }

    @Test
    void foreignAndExpiredTokensAreRejected() {
        withDecoder(decoder -> {
            assertThatThrownBy(() -> decoder.decode(token("someone-else", 60))).isInstanceOf(JwtException.class);
            assertThatThrownBy(() -> decoder.decode(token("smart-clinic", -3600))).isInstanceOf(JwtException.class);
        });
    }

    private void withDecoder(Consumer<JwtDecoder> test) {
        new ApplicationContextRunner().withUserConfiguration(JwksConfig.class)
                .withPropertyValues("app.jwks-url=http://localhost:" + identity.getAddress().getPort() + "/oauth2/jwks")
                .run(context -> test.accept(context.getBean(JwtDecoder.class)));
    }

    private String token(String issuer, int validForSeconds) {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key))).encode(JwtEncoderParameters.from(
                JwtClaimsSet.builder().issuer(issuer).subject("user")
                        .expiresAt(Instant.now().plusSeconds(validForSeconds)).build())).getTokenValue();
    }
}
