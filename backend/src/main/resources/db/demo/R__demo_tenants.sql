-- Demo data for local development and tests ONLY (loaded by the "dev" profile).
-- Two companies, Acme and Globex, so you can see tenant isolation working.
-- Every login's password is:  Demo@12345   (stored as a bcrypt hash)
--
-- "R__" means repeatable: Flyway re-runs it whenever the file changes, after all
-- V__ migrations. ON CONFLICT DO NOTHING makes re-running harmless.
-- Because RLS is FORCEd, even the table owner must set app.tenant_id before
-- inserting each company's rows, exactly like the application does.

INSERT INTO tenant (id, code, name) VALUES
    ('a0000000-0000-0000-0000-000000000001', 'acme',   'Acme Corp'),
    ('b0000000-0000-0000-0000-000000000001', 'globex', 'Globex Ltd')
ON CONFLICT (id) DO NOTHING;

-- ---- Acme -------------------------------------------------------------------
SELECT set_config('app.tenant_id', 'a0000000-0000-0000-0000-000000000001', true);

INSERT INTO employee (id, tenant_id, employee_code, first_name, last_name, work_email, joining_date) VALUES
    ('a0000000-0000-0000-0000-0000000000e1', 'a0000000-0000-0000-0000-000000000001', 'ACM001', 'Asha',  'Rao',    'asha@acme.test',  '2024-04-01'),
    ('a0000000-0000-0000-0000-0000000000e2', 'a0000000-0000-0000-0000-000000000001', 'ACM002', 'Vikram','Mehta',  'vikram@acme.test','2025-01-15')
ON CONFLICT (id) DO NOTHING;

INSERT INTO app_user (id, tenant_id, employee_id, email, password_hash, roles) VALUES
    ('a0000000-0000-0000-0000-0000000000a1', 'a0000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-0000000000e1',
     'asha@acme.test',   '$2a$10$5bAnQaI7nCohdkxStWX.TeOj5iPEWDHw4nvLpsOHhb2fXFVxRwD9y', '{EMPLOYEE,HR_ADMIN}'),
    ('a0000000-0000-0000-0000-0000000000a2', 'a0000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-0000000000e2',
     'vikram@acme.test', '$2a$10$5bAnQaI7nCohdkxStWX.TeOj5iPEWDHw4nvLpsOHhb2fXFVxRwD9y', '{EMPLOYEE}')
ON CONFLICT (id) DO NOTHING;

-- ---- Globex -----------------------------------------------------------------
SELECT set_config('app.tenant_id', 'b0000000-0000-0000-0000-000000000001', true);

INSERT INTO employee (id, tenant_id, employee_code, first_name, last_name, work_email, joining_date) VALUES
    ('b0000000-0000-0000-0000-0000000000e1', 'b0000000-0000-0000-0000-000000000001', 'GLX001', 'Rahul', 'Verma', 'rahul@globex.test', '2023-07-10')
ON CONFLICT (id) DO NOTHING;

INSERT INTO app_user (id, tenant_id, employee_id, email, password_hash, roles) VALUES
    ('b0000000-0000-0000-0000-0000000000a1', 'b0000000-0000-0000-0000-000000000001', 'b0000000-0000-0000-0000-0000000000e1',
     'rahul@globex.test', '$2a$10$5bAnQaI7nCohdkxStWX.TeOj5iPEWDHw4nvLpsOHhb2fXFVxRwD9y', '{EMPLOYEE,HR_ADMIN}')
ON CONFLICT (id) DO NOTHING;
