package com.corehr.hrms.platform.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

/**
 * A customer company. Deliberately has no {@code @TenantId}: it is the tenant.
 * Read-only for now; the platform console that creates tenants comes in Sprint 1.
 */
@Entity
@Table(name = "tenant")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JPA needs a no-arg constructor
class Tenant {

    @Id
    private UUID id;

    private String code;

    private String name;

    @Column(name = "time_zone")
    private String timeZone;

    private String status;

    @Column(name = "created_at")
    private Instant createdAt;
}
