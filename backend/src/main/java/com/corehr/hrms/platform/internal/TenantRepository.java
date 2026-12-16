package com.corehr.hrms.platform.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

interface TenantRepository extends JpaRepository<Tenant, UUID> {

    Optional<Tenant> findByCodeAndStatus(String code, String status);
}
