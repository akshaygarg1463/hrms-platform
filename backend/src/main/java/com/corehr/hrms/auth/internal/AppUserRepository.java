package com.corehr.hrms.auth.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/*
 * @Transactional on the interface matters: Spring Data only makes its built-in methods
 * (findById, findAll...) transactional. Our own query methods would otherwise run with no
 * transaction, so TenantAwareTransactionManager never sets app.tenant_id and RLS returns
 * zero rows. Safe (fails closed), but wrong, so every repository gets this line.
 */
@Transactional(readOnly = true)
interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    /** Only ever searches the current tenant (set by AuthService before calling). */
    Optional<AppUser> findByEmailIgnoreCase(String email);
}
