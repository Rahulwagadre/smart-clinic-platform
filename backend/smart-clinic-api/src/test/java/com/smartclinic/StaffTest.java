package com.smartclinic;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class StaffTest extends ApiTest {

    @Autowired
    JwtEncoder jwtEncoder;

    @Test
    void newDoctorAppearsInSchedulingAndMustChangeThePassword() throws Exception {
        TestClinic clinic = newClinic();
        String email = newEmail();
        ResultActions created = post("/staff", clinic.token(), staff(email, "DOCTOR")).andExpect(status().isCreated());
        get("/doctors", clinic.token())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Dr Rao"));

        String temporaryPassword = read(created, "$.temporaryPassword");
        String token = read(post("/auth/login", null, loginBody(email, temporaryPassword))
                .andExpect(jsonPath("$.user.mustChangePassword").value(true)), "$.token");
        get("/me", token).andExpect(status().isOk());
        get("/doctors", token).andExpect(status().isForbidden());

        String newToken = read(post("/auth/change-password", token, """
                {"currentPassword": "%s", "newPassword": "%s"}
                """.formatted(temporaryPassword, PASSWORD)).andExpect(status().isOk()), "$.token");
        get("/doctors", newToken).andExpect(status().isOk());
        post("/auth/login", null, loginBody(email, temporaryPassword)).andExpect(status().isUnauthorized());
    }

    @Test
    void refreshCookieRenewsTheLoginUntilLogout() throws Exception {
        TestClinic clinic = newClinic();
        Cookie cookie = refreshCookie(clinic.email());
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getSecure()).isTrue();
        assertThat(cookie.getAttribute("SameSite")).isEqualTo("Strict");

        String token = read(refresh(cookie).andExpect(status().isOk()), "$.token");
        get("/me", token).andExpect(status().isOk());

        mvc.perform(MockMvcRequestBuilders.post("/api/v1/auth/logout").cookie(cookie)).andExpect(status().isNoContent());
        refresh(cookie).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("SESSION_ENDED"));
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/auth/refresh")).andExpect(status().isUnauthorized());
    }

    @Test
    void anExpiredTokenCanStillBeRenewed() throws Exception {
        Cookie cookie = refreshCookie(newClinic().email());
        String expired = "Bearer " + jwtEncoder.encode(JwtEncoderParameters.from(JwtClaimsSet.builder()
                .issuer("smart-clinic").subject("user").expiresAt(Instant.now().minusSeconds(3600)).build())).getTokenValue();

        get("/me", expired.substring(7)).andExpect(status().isUnauthorized());
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/auth/refresh").cookie(cookie).header("Authorization", expired))
                .andExpect(status().isOk());
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/auth/logout").cookie(cookie).header("Authorization", expired))
                .andExpect(status().isNoContent());
    }

    @Test
    void deactivatedStaffLoseAccess() throws Exception {
        TestClinic clinic = newClinic();
        TestStaff doctor = newStaff(clinic, "DOCTOR");
        Cookie cookie = refreshCookie(doctor.email());

        call(HttpMethod.PATCH, "/staff/" + doctor.id(), clinic.token(), """
                {"name": "Dr Rao", "active": false}
                """).andExpect(status().isOk());

        refresh(cookie).andExpect(status().isUnauthorized());
        post("/auth/login", null, loginBody(doctor.email(), PASSWORD)).andExpect(status().isUnauthorized());
        get("/doctors", clinic.token())
                .andExpect(jsonPath("$[0].name").value("Dr Rao"))
                .andExpect(jsonPath("$[0].active").value(false));
    }

    @Test
    void adminsCannotBeCreatedOrChangedAsStaff() throws Exception {
        TestClinic clinic = newClinic();
        String adminId = read(get("/me", clinic.token()), "$.userId");

        post("/staff", clinic.token(), staff(newEmail(), "CLINIC_ADMIN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ROLE"));
        post("/staff/" + adminId + "/reset-password", clinic.token(), null).andExpect(status().isNotFound());
    }

    private Cookie refreshCookie(String email) throws Exception {
        return post("/auth/login", null, loginBody(email, PASSWORD)).andExpect(status().isOk())
                .andReturn().getResponse().getCookie("refresh_token");
    }

    private ResultActions refresh(Cookie cookie) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post("/api/v1/auth/refresh").cookie(cookie));
    }

    private static String staff(String email, String role) {
        return """
                {"name": "Dr Rao", "email": "%s", "role": "%s"}
                """.formatted(email, role);
    }
}
