-- V1: the three tables every later module depends on, plus row-level security.
-- Flyway runs this once, as hrms_owner, and records it in flyway_schema_history.
-- Never edit this file after it has run anywhere: add V2__..., V3__... instead.

-- ---------------------------------------------------------------------------
-- tenant: one row per customer company. This table is the only one WITHOUT
-- tenant_id and without RLS, because login has to find the company (by its
-- code, e.g. "acme") before we know which tenant the request belongs to.
-- The app role may only SELECT from it.
-- ---------------------------------------------------------------------------
CREATE TABLE tenant (
    id          uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    code        varchar(63)  NOT NULL UNIQUE,          -- subdomain / company code: acme -> acme.yourhr.com
    name        varchar(200) NOT NULL,
    time_zone   varchar(64)  NOT NULL DEFAULT 'Asia/Kolkata',
    status      varchar(20)  NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'SUSPENDED')),
    created_at  timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT tenant_code_format CHECK (code ~ '^[a-z0-9][a-z0-9-]{1,62}$')
);

-- ---------------------------------------------------------------------------
-- employee: the employee master (a minimal first version; Sprint 2 adds
-- department, designation, manager, job history and so on).
-- ---------------------------------------------------------------------------
CREATE TABLE employee (
    id             uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      uuid         NOT NULL REFERENCES tenant (id),
    employee_code  varchar(50)  NOT NULL,
    first_name     varchar(100) NOT NULL,
    last_name      varchar(100),
    work_email     varchar(254),
    joining_date   date,
    status         varchar(20)  NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'NOTICE', 'EXITED')),
    created_at     timestamptz  NOT NULL DEFAULT now(),
    updated_at     timestamptz  NOT NULL DEFAULT now(),
    version        bigint       NOT NULL DEFAULT 0,     -- optimistic locking (409 on conflicting edits)
    -- Employee codes only need to be unique inside one company.
    CONSTRAINT employee_code_per_tenant UNIQUE (tenant_id, employee_code),
    -- Lets other tables reference (tenant_id, id) together, see app_user below.
    CONSTRAINT employee_tenant_id_id UNIQUE (tenant_id, id)
);

-- ---------------------------------------------------------------------------
-- app_user: a login. Usually linked to an employee; a tenant admin who is not
-- on the payroll can exist without one.
-- ---------------------------------------------------------------------------
CREATE TABLE app_user (
    id             uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      uuid         NOT NULL REFERENCES tenant (id),
    employee_id    uuid,
    email          varchar(254) NOT NULL,
    password_hash  varchar(100) NOT NULL,                -- bcrypt, never the password itself
    roles          text[]       NOT NULL DEFAULT '{EMPLOYEE}',
    enabled        boolean      NOT NULL DEFAULT true,
    created_at     timestamptz  NOT NULL DEFAULT now(),
    updated_at     timestamptz  NOT NULL DEFAULT now(),
    version        bigint       NOT NULL DEFAULT 0,
    -- Composite foreign key: the linked employee must belong to the SAME tenant.
    -- A plain FK on employee_id alone would let an Acme login point at a Globex employee.
    CONSTRAINT app_user_employee_same_tenant
        FOREIGN KEY (tenant_id, employee_id) REFERENCES employee (tenant_id, id)
);
-- One login per email per company (case-insensitive). The same person may work for two tenants.
CREATE UNIQUE INDEX app_user_email_per_tenant ON app_user (tenant_id, lower(email));
CREATE UNIQUE INDEX app_user_one_login_per_employee ON app_user (tenant_id, employee_id) WHERE employee_id IS NOT NULL;

-- ---------------------------------------------------------------------------
-- Row-level security: the second lock.
-- At the start of every transaction the application runs
--     SELECT set_config('app.tenant_id', '<uuid>', true)      -- same as SET LOCAL
-- and these policies only let a row through when its tenant_id matches.
--   USING      filters rows you can see, update or delete.
--   WITH CHECK rejects inserts/updates that would write another tenant's id.
-- current_setting(..., true) returns NULL instead of failing when nothing was set,
-- and "tenant_id = NULL" is never true, so a forgotten context returns no rows.
-- FORCE makes the policies apply to the table owner (hrms_owner) as well.
-- ---------------------------------------------------------------------------
ALTER TABLE employee ENABLE ROW LEVEL SECURITY;
ALTER TABLE employee FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON employee
    USING      (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid);

ALTER TABLE app_user ENABLE ROW LEVEL SECURITY;
ALTER TABLE app_user FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON app_user
    USING      (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid);

-- ---------------------------------------------------------------------------
-- Privileges for the application role (${appRole} is a Flyway placeholder,
-- hrms_app by default). Least privilege: read-only on tenant, no DDL anywhere.
-- ---------------------------------------------------------------------------
GRANT USAGE ON SCHEMA public TO ${appRole};
GRANT SELECT ON tenant TO ${appRole};
GRANT SELECT, INSERT, UPDATE, DELETE ON employee, app_user TO ${appRole};
