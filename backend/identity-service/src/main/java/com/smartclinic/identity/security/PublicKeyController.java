package com.smartclinic.identity.security;

import com.nimbusds.jose.jwk.JWKSet;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

/** Gives the other services the public key for checking login tokens. The gateway does not forward this path. */
@RestController
public class PublicKeyController {

    static final String PATH = "/oauth2/jwks";

    private final Map<String, Object> publicKeys;

    public PublicKeyController(JWKSet jwtKeys) {
        // Leaves out the private parts.
        this.publicKeys = jwtKeys.toPublicJWKSet().toJSONObject();
    }

    @GetMapping(PATH)
    public Map<String, Object> publicKeys() {
        return publicKeys;
    }
}
