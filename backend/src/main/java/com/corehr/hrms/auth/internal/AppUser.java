package com.corehr.hrms.auth.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.TenantId;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

/**
 * A login account. Belongs to exactly one tenant; the same email can exist in two tenants
 * as two separate accounts.
 *
 * <p>The link to the employee is a plain UUID, not a JPA relationship to the Employee
 * entity, because modules must not reach into each other's tables.
 */
@Entity
@Table(name = "app_user")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class AppUser {

    @Id
    private UUID id;

    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "employee_id")
    private UUID employeeId;

    private String email;

    @Column(name = "password_hash")
    private String passwordHash;

    /**
     * Fixed roles for Phase 1 (EMPLOYEE, MANAGER, HR_ADMIN, TENANT_ADMIN). Sprint 1 turns these into
     * permissions (LEAVE_APPROVE, ...) so the code checks permissions, never role names.
     */
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "roles", columnDefinition = "text[]")
    private String[] roles;

    private boolean enabled;

    @Version
    private long version;
}
