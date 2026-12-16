package com.corehr.hrms.platform.internal;

import com.corehr.hrms.platform.TenantContext;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;

import java.util.UUID;

/**
 * Lock 1 of 2 (application side): tells Hibernate the current tenant.
 *
 * <p>Every entity with a {@code @TenantId} field gets it filled in on insert, and every
 * JPQL/Criteria query on it gets {@code where tenant_id = ?} added automatically.
 *
 * <p>When no tenant is set we return an all-zero UUID that matches no company, so a
 * forgotten context finds nothing and cannot write anything, instead of failing open.
 */
class TenantIdentifierResolver implements CurrentTenantIdentifierResolver<UUID> {

    static final UUID NO_TENANT = new UUID(0L, 0L);

    @Override
    public UUID resolveCurrentTenantIdentifier() {
        return TenantContext.current().orElse(NO_TENANT);
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        // If a session is somehow reused, Hibernate checks it still belongs to the current tenant.
        return true;
    }
}
