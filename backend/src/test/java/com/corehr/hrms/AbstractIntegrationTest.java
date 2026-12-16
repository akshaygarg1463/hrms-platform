package com.corehr.hrms;

import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * Starts ONE real PostgreSQL 16 in Docker for the whole test run and points the app at it.
 *
 * <p>We deliberately do NOT use {@code @ServiceConnection} here. It would connect the app as the
 * container's superuser ("postgres"), and PostgreSQL skips row-level security for superusers,
 * so the RLS tests would pass for the wrong reason. Instead we create the same two roles as
 * docker-compose (same init script) and connect exactly like production: Flyway as hrms_owner,
 * the application as hrms_app.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev") // demo tenants Acme + Globex and the dev JWT secret
public abstract class AbstractIntegrationTest {

    // Demo data IDs from db/demo/R__demo_tenants.sql
    protected static final UUID ACME = UUID.fromString("a0000000-0000-0000-0000-000000000001");
    protected static final UUID GLOBEX = UUID.fromString("b0000000-0000-0000-0000-000000000001");
    protected static final UUID ACME_EMPLOYEE_ASHA = UUID.fromString("a0000000-0000-0000-0000-0000000000e1");
    protected static final UUID GLOBEX_EMPLOYEE_RAHUL = UUID.fromString("b0000000-0000-0000-0000-0000000000e1");
    protected static final String DEMO_PASSWORD = "Demo@12345";

    protected static final String APP_USER = "hrms_app";
    protected static final String APP_PASSWORD = "hrms_app_dev";

    @SuppressWarnings("resource") // stopped by Testcontainers' Ryuk container when the JVM exits
    protected static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("hrms")
            .withUsername("postgres")
            .withPassword("postgres")
            .withCopyFileToContainer(MountableFile.forHostPath(rolesScript()),
                    "/docker-entrypoint-initdb.d/01-roles.sql");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", () -> APP_USER);
        registry.add("spring.datasource.password", () -> APP_PASSWORD);
        registry.add("spring.flyway.user", () -> "hrms_owner");
        registry.add("spring.flyway.password", () -> "hrms_owner_dev");
    }

    /** The init script lives at the repo root; tests usually run from backend/. */
    private static Path rolesScript() {
        for (Path candidate : new Path[]{
                Path.of("..", "docker", "postgres", "init", "01-roles.sql"),
                Path.of("docker", "postgres", "init", "01-roles.sql")}) {
            if (Files.exists(candidate)) {
                return candidate.toAbsolutePath();
            }
        }
        throw new IllegalStateException("Cannot find docker/postgres/init/01-roles.sql from " + Path.of("").toAbsolutePath());
    }
}
