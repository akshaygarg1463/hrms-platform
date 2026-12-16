-- Runs once, as the Postgres superuser, when the database container is first created
-- (docker-compose mounts this folder into /docker-entrypoint-initdb.d; the tests copy it in too).
--
-- Why two roles?
--   hrms_owner : owns the tables. Flyway connects as this role to create and change them.
--   hrms_app   : what the running application connects as. It can read and write rows,
--                but it does NOT own the tables, is NOT a superuser and does NOT have
--                BYPASSRLS. That matters: PostgreSQL skips row-level security for
--                superusers and for roles with BYPASSRLS, so if the app connected as
--                "postgres" every RLS policy would silently do nothing.
--
-- These passwords are for local development only. Real environments get their own
-- passwords from a secret store (Azure Key Vault) and never from this file.

CREATE ROLE hrms_owner LOGIN PASSWORD 'hrms_owner_dev' NOSUPERUSER NOCREATEROLE NOCREATEDB NOBYPASSRLS;
CREATE ROLE hrms_app   LOGIN PASSWORD 'hrms_app_dev'   NOSUPERUSER NOCREATEROLE NOCREATEDB NOBYPASSRLS;

-- Since PostgreSQL 15 only the schema owner may create tables in "public".
ALTER SCHEMA public OWNER TO hrms_owner;
GRANT CONNECT ON DATABASE hrms TO hrms_owner, hrms_app;
