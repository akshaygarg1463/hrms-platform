package com.corehr.hrms.platform;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Holds "which company is this request for?" for the current thread.
 *
 * <p>Set by {@code TenantContextFilter} from the JWT on every API request, and by
 * {@link #callAs} for code that runs outside a request (login, scheduled jobs).
 * Everything that touches tenant data reads it from here: Hibernate's {@code @TenantId}
 * and the {@code SET LOCAL app.tenant_id} that row-level security checks.
 *
 * <p>A ThreadLocal works because Spring MVC serves each request on one thread. It must
 * always be cleared afterwards, because server threads are reused for other requests,
 * possibly for another company.
 */
public final class TenantContext {

    private static final ThreadLocal<UUID> CURRENT = new ThreadLocal<>();

    private TenantContext() {
    }

    public static Optional<UUID> current() {
        return Optional.ofNullable(CURRENT.get());
    }

    public static UUID require() {
        UUID tenantId = CURRENT.get();
        if (tenantId == null) {
            throw new IllegalStateException("No tenant in context");
        }
        return tenantId;
    }

    public static void set(UUID tenantId) {
        CURRENT.set(tenantId);
    }

    public static void clear() {
        CURRENT.remove();
    }

    /**
     * Runs {@code work} as the given tenant and restores the previous value afterwards.
     * Scheduled jobs will use this to loop over tenants one at a time.
     */
    public static <T> T callAs(UUID tenantId, Supplier<T> work) {
        UUID previous = CURRENT.get();
        CURRENT.set(tenantId);
        try {
            return work.get();
        } finally {
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        }
    }
}
