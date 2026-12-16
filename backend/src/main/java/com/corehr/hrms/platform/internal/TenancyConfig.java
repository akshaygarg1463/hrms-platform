package com.corehr.hrms.platform.internal;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.cfg.AvailableSettings;
import org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/** Wires both tenant-isolation locks into Spring. */
@Configuration
class TenancyConfig {

    /** Registers the resolver with Hibernate (enables @TenantId discriminator multi-tenancy). */
    @Bean
    HibernatePropertiesCustomizer tenantResolverCustomizer() {
        TenantIdentifierResolver resolver = new TenantIdentifierResolver();
        return properties -> properties.put(AvailableSettings.MULTI_TENANT_IDENTIFIER_RESOLVER, resolver);
    }

    /**
     * Replaces Spring Boot's default JPA transaction manager (Boot backs off when it sees
     * our bean) with one that also sets app.tenant_id for row-level security.
     */
    @Bean
    PlatformTransactionManager transactionManager(EntityManagerFactory emf) {
        return new TenantAwareTransactionManager(emf);
    }
}
