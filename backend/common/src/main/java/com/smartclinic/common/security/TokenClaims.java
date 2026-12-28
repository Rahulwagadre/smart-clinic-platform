package com.smartclinic.common.security;

/** The names used inside a login token. */
public final class TokenClaims {

    public static final String ISSUER = "smart-clinic";
    public static final String CLINIC_ID = "clinicId";
    public static final String ROLE = "role";
    public static final String MUST_CHANGE_PASSWORD = "mustChangePassword";

    private TokenClaims() {
    }
}
