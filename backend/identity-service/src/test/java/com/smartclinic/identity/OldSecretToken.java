package com.smartclinic.identity;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/** Builds the kind of token an attacker could have made with the secret that used to be in the code. */
final class OldSecretToken {

    private OldSecretToken() {
    }

    static String create(UUID clinicId) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer("smart-clinic")
                .subject(UUID.randomUUID().toString())
                .claim("clinicId", clinicId.toString())
                .claim("role", "CLINIC_ADMIN")
                .expirationTime(Date.from(Instant.now().plusSeconds(600)))
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        jwt.sign(new MACSigner("mysecretkeymysecretkeymysecretkey"));
        return jwt.serialize();
    }
}
