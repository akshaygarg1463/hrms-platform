package com.corehr.hrms;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.startsWith;

/**
 * The Sprint 0 milestone, end to end through HTTP: two companies, isolated logins.
 * This is the start of the tenant-isolation suite the spec calls non-negotiable:
 * every new endpoint should get a "tenant A asks for tenant B's ID -> 404" test here.
 */
class TenantIsolationTest extends AbstractIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    @Test
    void acmeUserGets404ForGlobexEmployee() throws Exception {
        String acmeToken = login("acme", "asha@acme.test");

        // The Globex employee exists, but to an Acme user it must look like it doesn't.
        mvc.perform(get("/api/v1/employees/{id}", GLOBEX_EMPLOYEE_RAHUL).header("Authorization", "Bearer " + acmeToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("EMPLOYEE_NOT_FOUND"));
    }

    @Test
    void acmeUserCanReadAcmeEmployee() throws Exception {
        String acmeToken = login("acme", "vikram@acme.test");

        mvc.perform(get("/api/v1/employees/{id}", ACME_EMPLOYEE_ASHA).header("Authorization", "Bearer " + acmeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employeeCode").value("ACM001"))
                .andExpect(jsonPath("$.tenantId").doesNotExist());
    }

    @Test
    void employeeListOnlyContainsOwnCompany() throws Exception {
        mvc.perform(get("/api/v1/employees").header("Authorization", "Bearer " + login("acme", "asha@acme.test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].employeeCode", everyItem(startsWith("ACM"))));

        mvc.perform(get("/api/v1/employees").header("Authorization", "Bearer " + login("globex", "rahul@globex.test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].employeeCode").value("GLX001"));
    }

    @Test
    void searchCannotFindOtherCompanysEmployees() throws Exception {
        mvc.perform(get("/api/v1/employees").param("search", "Rahul")
                        .header("Authorization", "Bearer " + login("acme", "asha@acme.test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(0));
    }

    @Test
    void meReturnsIdentityFromToken() throws Exception {
        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + login("acme", "asha@acme.test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tenantId").value(ACME.toString()))
                .andExpect(jsonPath("$.tenantCode").value("acme"))
                .andExpect(jsonPath("$.employeeId").value(ACME_EMPLOYEE_ASHA.toString()))
                .andExpect(jsonPath("$.roles[1]").value("HR_ADMIN"));
    }

    @Test
    void loginFailuresAllLookTheSame() throws Exception {
        // Wrong password, unknown email, unknown company, and a real user at the wrong company:
        // same 401 and same code, so the login form can't be used to probe who exists.
        expectLoginFails("acme", "asha@acme.test", "wrong-password");
        expectLoginFails("acme", "nobody@acme.test", DEMO_PASSWORD);
        expectLoginFails("initech", "asha@acme.test", DEMO_PASSWORD);
        expectLoginFails("globex", "asha@acme.test", DEMO_PASSWORD);
    }

    @Test
    void requestsWithoutValidTokenAreRejected() throws Exception {
        mvc.perform(get("/api/v1/employees")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/employees").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void editingTenantIdInsideTheTokenBreaksTheSignature() throws Exception {
        // An attacker takes a real Acme token and rewrites tenant_id to Globex's.
        String[] parts = login("acme", "asha@acme.test").split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        String forgedPayload = payload.replace(ACME.toString(), GLOBEX.toString());
        String forged = parts[0] + "."
                + Base64.getUrlEncoder().withoutPadding().encodeToString(forgedPayload.getBytes(StandardCharsets.UTF_8))
                + "." + parts[2];

        mvc.perform(get("/api/v1/employees/{id}", GLOBEX_EMPLOYEE_RAHUL).header("Authorization", "Bearer " + forged))
                .andExpect(status().isUnauthorized());
    }

    // ---------------------------------------------------------------------------------------

    private String login(String companyCode, String email) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(companyCode, email, DEMO_PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode node = json.readTree(body);
        return node.get("accessToken").asText();
    }

    private void expectLoginFails(String companyCode, String email, String password) throws Exception {
        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(companyCode, email, password)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    private String loginJson(String companyCode, String email, String password) throws Exception {
        return json.writeValueAsString(new java.util.LinkedHashMap<>(java.util.Map.of(
                "companyCode", companyCode, "email", email, "password", password)));
    }
}
