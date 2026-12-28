package com.smartclinic;

import com.smartclinic.common.security.JwtService;
import com.smartclinic.common.security.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AccessTest extends ApiTest {

    @Autowired
    JwtService jwtService;

    @Test
    void newClinicCanSignUpAndLogIn() throws Exception {
        String email = newEmail();

        post("/clinics", null, signupBody(email))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Test Clinic"));

        String token = read(post("/auth/login", null, loginBody(email, PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("CLINIC_ADMIN"))
                .andExpect(content().string(not(containsString("password")))), "$.token");

        get("/me", token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.clinicName").value("Test Clinic"));
    }

    @Test
    void sameEmailCannotSignUpTwiceEvenInDifferentCase() throws Exception {
        String email = newEmail();
        post("/clinics", null, signupBody(email)).andExpect(status().isCreated());

        post("/clinics", null, signupBody(email.toUpperCase()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));

        post("/auth/login", null, loginBody(email, PASSWORD)).andExpect(status().isOk());
    }

    @Test
    void wrongPasswordAndUnknownEmailGiveTheSameAnswer() throws Exception {
        TestClinic clinic = newClinic();

        for (String email : new String[]{clinic.email(), newEmail()}) {
            post("/auth/login", null, loginBody(email, "WrongPassword"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }
    }

    @Test
    void invalidSignupListsTheFields() throws Exception {
        post("/clinics", null, """
                {"clinicName": "", "email": "not-an-email", "password": "short", "phone": "9"}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.clinicName").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void requestsNeedAValidToken() throws Exception {
        get("/doctors", null).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        get("/doctors", "made.up.token").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void tokenSignedWithTheOldPublicSecretIsRejected() throws Exception {
        // Signed with "mysecretkeymysecretkeymysecretkey", which was committed to the public repo.
        String forged = OldSecretToken.create(UUID.randomUUID());

        get("/doctors", forged).andExpect(status().isUnauthorized());
    }

    @Test
    void onlyAdminsCanChangeTheSetup() throws Exception {
        String token = jwtService.createToken(UUID.randomUUID(), UUID.randomUUID(), Role.RECEPTIONIST);

        post("/doctors", token, """
                {"name": "Dr Test", "email": "doctor@example.com", "phone": "9000000001", "specialization": "General"}
                """)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        get("/clinic-settings", token).andExpect(status().isForbidden());
        get("/doctors", token).andExpect(status().isOk());
    }

    @Test
    void onlyKnownWebsitesMayCallTheApi() throws Exception {
        mvc.perform(options("/api/v1/auth/login")
                        .header("Origin", "http://localhost:5173").header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk());
        mvc.perform(options("/api/v1/auth/login")
                        .header("Origin", "https://evil.example").header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    @Test
    void unknownUrlAndBadIdAreClientErrors() throws Exception {
        TestClinic clinic = newClinic();
        get("/nothing-here", clinic.token()).andExpect(status().isNotFound());
        get("/doctors/not-a-uuid/availability", clinic.token()).andExpect(status().isBadRequest());
    }
}
