package com.corehr.hrms.employee.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.TenantId;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Employee master record (minimal Sprint 0 version).
 *
 * <p>{@code @TenantId} is the important line: Hibernate fills this column from the current
 * tenant on insert and adds {@code tenant_id = <current tenant>} to every query on this entity.
 * Code in this module never has to remember to filter by tenant.
 */
@Entity
@Table(name = "employee")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Employee {

    @Id
    private UUID id;

    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "employee_code")
    private String employeeCode;

    @Column(name = "first_name")
    private String firstName;

    @Column(name = "last_name")
    private String lastName;

    @Column(name = "work_email")
    private String workEmail;

    @Column(name = "joining_date")
    private LocalDate joiningDate;

    private String status;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", insertable = false)
    private Instant updatedAt;

    /** Optimistic locking: two HR admins editing the same employee can't overwrite each other. */
    @Version
    private long version;
}
