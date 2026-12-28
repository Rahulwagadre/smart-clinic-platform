package com.smartclinic.identity;

import com.smartclinic.common.demo.DemoData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@TestPropertySource(properties = "app.demo.enabled=true")
class DemoTest extends IdentityTest {

    @Autowired
    DemoData demoData;

    @Test
    void eachRoleOfBothClinicsIsOneClickAway() throws Exception {
        get("/auth/demo-accounts", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6))
                .andExpect(jsonPath("$[0].clinicName").value("Lakeside Dental Care"));
        for (String role : List.of("CLINIC_ADMIN", "RECEPTIONIST", "DOCTOR")) {
            get("/me", login(role)).andExpect(jsonPath("$.demo").value(true)).andExpect(jsonPath("$.role").value(role));
        }
    }

    @Test
    void aResetRemovesNewStaffAndLeavesOtherClinicsAlone() throws Exception {
        TestClinic other = newClinic();
        newStaff(other, "DOCTOR");
        String admin = login("CLINIC_ADMIN");
        post("/staff", admin, """
                {"name": "Left by a visitor", "email": "%s", "role": "DOCTOR"}
                """.formatted(newEmail())).andExpect(status().isCreated());

        demoData.reset();

        get("/staff", admin).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3));
        get("/staff", other.token()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void visitorsCannotLockEachOtherOut() throws Exception {
        String admin = login("CLINIC_ADMIN");
        List<String> ids = read(get("/staff", admin), "$[?(@.name == 'Dr Meera Rao')].id");
        String staff = "/staff/" + ids.getFirst();
        call(HttpMethod.PATCH, staff, admin, """
                {"name": "X", "active": false}
                """).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DEMO_LOGIN"));
        post(staff + "/reset-password", admin, null).andExpect(status().isConflict());
        post("/auth/login", null, loginBody("demo-admin1@smart-clinic.example", "!")).andExpect(status().isUnauthorized());
    }

    @Test
    void demoLoginOpensNoOtherAccount() throws Exception {
        String realUser = read(get("/me", newClinic().token()), "$.userId");
        demoLogin(realUser).andExpect(status().isNotFound());
    }

    private String login(String role) throws Exception {
        List<String> ids = read(get("/auth/demo-accounts", null),
                "$[?(@.clinicName == 'Sunrise Family Clinic' && @.role == '" + role + "')].userId");
        return read(demoLogin(ids.getFirst()).andExpect(status().isOk()), "$.token");
    }

    private ResultActions demoLogin(String userId) throws Exception {
        return post("/auth/demo-login", null, "{\"userId\": \"" + userId + "\"}");
    }
}
