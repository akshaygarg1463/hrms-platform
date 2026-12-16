package com.corehr.hrms.platform;

import java.util.Optional;

/** Public API of the platform module for finding tenants. */
public interface TenantDirectory {

    /** Finds an ACTIVE tenant by its company code (the subdomain), e.g. "acme". */
    Optional<TenantInfo> findActiveByCode(String code);
}
