package com.corehr.hrms.auth.internal;

import com.corehr.hrms.platform.TenantContext;
import com.corehr.hrms.platform.TenantDirectory;
import com.corehr.hrms.platform.TenantInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final TenantDirectory tenants;
    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokens;
    /** Used to spend the same bcrypt time when the user doesn't exist (see below). */
    private final String dummyHash;

    AuthService(TenantDirectory tenants, AppUserRepository users, PasswordEncoder passwordEncoder, TokenService tokens) {
        this.tenants = tenants;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    TokenResponse login(LoginRequest request) {
        // 1. Which company? Resolved from the company code (later: from the subdomain).
        TenantInfo tenant = tenants.findActiveByCode(request.companyCode()).orElse(null);

        // 2. Look the user up INSIDE that tenant. Setting the context first means both
        //    @TenantId and row-level security restrict the search to this company's users.
        Optional<AppUser> user = tenant == null
                ? Optional.empty()
                : TenantContext.callAs(tenant.id(), () -> users.findByEmailIgnoreCase(request.email().trim()));

        // 3. Check the password. If there is no such user we still run bcrypt against a dummy
        //    hash, so the response takes the same time and doesn't reveal which emails exist.
        boolean ok = user.filter(AppUser::isEnabled)
                .map(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseGet(() -> {
                    passwordEncoder.matches(request.password(), dummyHash);
                    return false;
                });

        if (!ok) {
            log.info("Failed login for company code '{}'", request.companyCode());
            throw new InvalidLoginException();
        }
        // Sprint 1: lockout after 5 failures, refresh tokens, audit log entry.
        return tokens.issue(user.get(), tenant);
    }
}
