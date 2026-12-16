package com.corehr.hrms.platform.internal;

import com.corehr.hrms.platform.TenantContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.Session;
import org.springframework.orm.jpa.EntityManagerHolder;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.sql.PreparedStatement;
import java.util.UUID;

/**
 * Lock 2 of 2 (database side): at the start of EVERY transaction, tells PostgreSQL
 * which tenant this transaction is for, so the row-level security policies can check it.
 *
 * <p>We use {@code set_config('app.tenant_id', ?, true)}, which is the function form of
 * {@code SET LOCAL}: the third argument {@code true} means "only until this transaction
 * ends". Two reasons for the function form:
 * <ul>
 *   <li>It accepts a bind parameter ({@code ?}); {@code SET LOCAL} does not, and building
 *       SQL by string concatenation is how SQL injection happens.</li>
 *   <li>Being transaction-local, the value disappears at commit/rollback, so a pooled
 *       connection handed to the next request never carries the previous tenant.</li>
 * </ul>
 * With no tenant in context we set an empty string, which the policies treat as "no rows".
 */
class TenantAwareTransactionManager extends JpaTransactionManager {

    TenantAwareTransactionManager(EntityManagerFactory emf) {
        super(emf);
    }

    @Override
    protected void doBegin(Object transaction, TransactionDefinition definition) {
        super.doBegin(transaction, definition);

        EntityManagerHolder holder =
                (EntityManagerHolder) TransactionSynchronizationManager.getResource(obtainEntityManagerFactory());
        EntityManager em = holder.getEntityManager();
        String tenantId = TenantContext.current().map(UUID::toString).orElse("");

        em.unwrap(Session.class).doWork(connection -> {
            try (PreparedStatement ps = connection.prepareStatement("select set_config('app.tenant_id', ?, true)")) {
                ps.setString(1, tenantId);
                ps.execute();
            }
        });
    }
}
