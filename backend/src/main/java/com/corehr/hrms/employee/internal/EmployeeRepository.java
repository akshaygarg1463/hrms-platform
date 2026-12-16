package com.corehr.hrms.employee.internal;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

/**
 * Notice there is no tenantId parameter anywhere. Tenant filtering is not the caller's job:
 * Hibernate's @TenantId adds it, and PostgreSQL RLS enforces it again underneath.
 */
/*
 * @Transactional on the interface matters: Spring Data only makes its built-in methods
 * (findById, findAll...) transactional. Our own query methods would otherwise run with no
 * transaction, so TenantAwareTransactionManager never sets app.tenant_id and RLS returns
 * zero rows. Safe (fails closed), but wrong, so every repository gets this line.
 */
@Transactional(readOnly = true)
interface EmployeeRepository extends JpaRepository<Employee, UUID> {

    @Query("""
            select e from Employee e
            where lower(e.firstName) like lower(concat('%', :q, '%'))
               or lower(e.lastName) like lower(concat('%', :q, '%'))
               or lower(e.employeeCode) like lower(concat('%', :q, '%'))
            """)
    Page<Employee> search(@Param("q") String query, Pageable pageable);
}
