package com.corehr.hrms.platform;

import java.util.UUID;

/** Read-only view of a tenant that other modules may use (they never see the entity). */
public record TenantInfo(UUID id, String code, String name, String timeZone) {
}
