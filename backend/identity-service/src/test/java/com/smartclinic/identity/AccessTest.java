package com.smartclinic.identity;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AccessTest extends IdentityTest {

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
        get("/me", null).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        get("/me", "made.up.token").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void onlyThePublicKeyIsPublished() throws Exception {
        mvc.perform(MockMvcRequestBuilders.get("/oauth2/jwks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].n").exists())
                .andExpect(jsonPath("$.keys[0].d").doesNotExist())
                .andExpect(jsonPath("$.keys[0].p").doesNotExist());
    }

    @Test
    void tokenSignedWithTheOldPublicSecretIsRejected() throws Exception {
        // Signed with "mysecretkeymysecretkeymysecretkey", which was committed to the public repo.
        String forged = OldSecretToken.create(UUID.randomUUID());

        get("/me", forged).andExpect(status().isUnauthorized());
    }

    @Test
    void onlyAdminsManageStaff() throws Exception {
        TestClinic clinic = newClinic();
        for (String role : new String[]{"RECEPTIONIST", "DOCTOR"}) {
            TestStaff staff = newStaff(clinic, role);
            get("/staff", staff.token()).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
            post("/staff", staff.token(), """
                    {"name": "X", "email": "%s", "role": "DOCTOR"}
                    """.formatted(newEmail())).andExpect(status().isForbidden());
            post("/staff/" + staff.id() + "/reset-password", staff.token(), null).andExpect(status().isForbidden());
        }
    }

    @Test
    void staffOfAnotherClinicLookMissing() throws Exception {
        String staffOfB = newStaff(newClinic(), "RECEPTIONIST").id();
        String adminOfA = newClinic().token();

        get("/staff", adminOfA).andExpect(jsonPath("$.length()").value(0));
        call(HttpMethod.PATCH, "/staff/" + staffOfB, adminOfA, "{\"name\": \"X\", \"active\": false}").andExpect(status().isNotFound());
        post("/staff/" + staffOfB + "/reset-password", adminOfA, null).andExpect(status().isNotFound());
    }

    @Test
    void passwordGuessingIsBlockedForFifteenMinutes() throws Exception {
        TestClinic clinic = newClinic();
        for (int i = 0; i < 10; i++) {
            post("/auth/login", null, loginBody(clinic.email(), "wrong-password")).andExpect(status().isUnauthorized());
        }
        post("/auth/login", null, loginBody(clinic.email(), PASSWORD))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_ATTEMPTS"));

        clock.set(TestClock.MONDAY, "08:16");
        post("/auth/login", null, loginBody(clinic.email(), PASSWORD)).andExpect(status().isOk());
    }

    @Test
    void demoLoginsDoNotExistUnlessTheDemoIsOn() throws Exception {
        get("/auth/demo-accounts", null).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        post("/auth/demo-login", null, "{\"userId\": \"00000000-0000-0000-0000-000000000001\"}").andExpect(status().isNotFound());
    }

    @Test
    void unknownUrlAndBadIdAreClientErrors() throws Exception {
        TestClinic clinic = newClinic();
        get("/nothing-here", clinic.token()).andExpect(status().isNotFound());
        call(HttpMethod.PATCH, "/staff/not-a-uuid", clinic.token(), "{\"name\": \"X\", \"active\": false}").andExpect(status().isBadRequest());
    }
}
