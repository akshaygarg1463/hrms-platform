package com.corehr.hrms;

import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests the DATABASE lock on its own, with plain JDBC and no Spring or Hibernate in the way.
 * This is what protects us if application code ever forgets a tenant filter, for example in
 * a hand-written native SQL query: PostgreSQL itself refuses to return another company's rows.
 */
class RowLevelSecurityTest extends AbstractIntegrationTest {

    @Test
    void appRoleIsSubjectToRls() throws Exception {
        // If this ever fails, every other RLS test is meaningless: superusers and BYPASSRLS roles skip policies.
        try (Connection c = appConnection(); Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("select rolsuper, rolbypassrls from pg_roles where rolname = current_user")) {
            rs.next();
            assertThat(rs.getBoolean("rolsuper")).as("app role is superuser").isFalse();
            assertThat(rs.getBoolean("rolbypassrls")).as("app role has BYPASSRLS").isFalse();
        }
    }

    @Test
    void withoutTenantSetNoRowsAreVisible() throws Exception {
        try (Connection c = appConnection()) {
            c.setAutoCommit(false);
            assertThat(count(c, "select count(*) from employee")).isZero();
            assertThat(count(c, "select count(*) from app_user")).isZero();
            c.rollback();
        }
    }

    @Test
    void tenantSettingLimitsRowsEvenWithoutAWhereClause() throws Exception {
        try (Connection c = appConnection()) {
            c.setAutoCommit(false);
            setTenant(c, ACME);
            // No "where tenant_id = ..." anywhere: the policy adds it.
            assertThat(count(c, "select count(*) from employee")).isEqualTo(2);
            assertThat(count(c, "select count(*) from employee where id = '" + GLOBEX_EMPLOYEE_RAHUL + "'")).isZero();
            c.rollback();
        }
    }

    @Test
    void cannotInsertRowsForAnotherTenant() throws Exception {
        try (Connection c = appConnection()) {
            c.setAutoCommit(false);
            setTenant(c, ACME);
            assertThatThrownBy(() -> {
                try (PreparedStatement ps = c.prepareStatement(
                        "insert into employee (tenant_id, employee_code, first_name) values (?, 'HACK1', 'Mallory')")) {
                    ps.setObject(1, GLOBEX);
                    ps.executeUpdate();
                }
            }).isInstanceOf(SQLException.class).hasMessageContaining("row-level security");
            c.rollback();
        }
    }

    @Test
    void tenantSettingEndsWithTheTransaction() throws Exception {
        // set_config(..., true) is SET LOCAL: when the transaction ends the value is gone, so a pooled
        // connection reused by the next request (maybe another company) starts with no tenant.
        try (Connection c = appConnection()) {
            c.setAutoCommit(false);
            setTenant(c, ACME);
            assertThat(count(c, "select count(*) from employee")).isEqualTo(2);
            c.commit();

            assertThat(count(c, "select count(*) from employee")).isZero();
            c.rollback();
        }
    }

    // ---------------------------------------------------------------------------------------

    private static Connection appConnection() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), APP_USER, APP_PASSWORD);
    }

    private static void setTenant(Connection c, UUID tenant) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("select set_config('app.tenant_id', ?, true)")) {
            ps.setString(1, tenant.toString());
            ps.execute();
        }
    }

    private static long count(Connection c, String sql) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            rs.next();
            return rs.getLong(1);
        }
    }
}
