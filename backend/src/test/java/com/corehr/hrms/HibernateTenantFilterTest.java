package com.corehr.hrms;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests the APPLICATION lock on its own. Here the app connects as the Postgres superuser,
 * which ignores row-level security, so only Hibernate's @TenantId stands between tenants.
 * (Never run the real app like this; it is done here only to switch the database lock off.)
 */
class HibernateTenantFilterTest extends AbstractIntegrationTest {

    @DynamicPropertySource
    static void connectAsSuperuser(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "postgres");
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    @Test
    void hibernateAloneKeepsTenantsApart() throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "companyCode", "acme", "email", "asha@acme.test", "password", DEMO_PASSWORD))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = json.readTree(body).get("accessToken").asText();

        mvc.perform(get("/api/v1/employees").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].employeeCode", everyItem(startsWith("ACM"))));

        mvc.perform(get("/api/v1/employees/{id}", GLOBEX_EMPLOYEE_RAHUL).header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }
}
