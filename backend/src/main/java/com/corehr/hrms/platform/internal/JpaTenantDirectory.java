package com.corehr.hrms.platform.internal;

import com.corehr.hrms.platform.TenantDirectory;
import com.corehr.hrms.platform.TenantInfo;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Optional;

@Service
class JpaTenantDirectory implements TenantDirectory {

    private final TenantRepository tenants;

    JpaTenantDirectory(TenantRepository tenants) {
        this.tenants = tenants;
    }

    @Override
    public Optional<TenantInfo> findActiveByCode(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        return tenants.findByCodeAndStatus(code.trim().toLowerCase(Locale.ROOT), "ACTIVE")
                .map(t -> new TenantInfo(t.getId(), t.getCode(), t.getName(), t.getTimeZone()));
    }
}
