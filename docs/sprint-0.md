# Sprint 0: the foundation, step by step

**Milestone:** two companies, Acme and Globex, live in one database. An Acme employee logs in,
calls the API, and only ever sees Acme's data. Asking for a Globex employee's ID returns 404.

Everything later (leave, attendance, KRAs, the AI assistant) sits on top of this. Multi-tenancy
is the hardest thing to add after the fact, which is why it comes first.

> **Base package:** the code uses `com.corehr.hrms`. That was a placeholder choice. If you want
> your company's name in it (for example `com.yourcompany.hrms`), rename it now, while there are
> only a handful of files: in IntelliJ, right-click the package → Refactor → Rename, then change
> `groupId` in `backend/pom.xml`.

---

## The journey of one request

```
 Mobile / web                        backend
 ────────────                        ───────
 POST /api/v1/auth/login  ───────►  AuthService
 {companyCode, email, password}       1. tenant table: "acme" → tenant id
                                      2. TenantContext = acme, look up the email (only in Acme)
                                      3. bcrypt check
 ◄─────────── JWT  {sub, tenant_id, employee_id, roles}, signed, valid 15 minutes

 GET /api/v1/employees/{id}  ──────► Spring Security: is the signature valid? expired?
 Authorization: Bearer <JWT>          TenantContextFilter: TenantContext = token.tenant_id
                                      Transaction starts:
                                        SET LOCAL app.tenant_id = '<acme id>'      (lock 2)
                                      Hibernate: ... WHERE tenant_id = '<acme id>'  (lock 1)
                                      PostgreSQL RLS: hide rows where tenant_id ≠ app.tenant_id
                                      Globex row → invisible → 404
                                      finally: TenantContext cleared
```

The key idea: **the tenant comes only from the signed token.** The client never sends a tenant
ID or employee ID that we trust. The AI assistant will rely on exactly this later: its tools read
"who is asking" from the token, so there is no way to ask on someone else's behalf.

---

## Step 1: project skeleton

**What:** `backend/pom.xml`, the Maven wrapper (`mvnw`, `mvnw.cmd`, `.mvn/`), `docker-compose.yml`.

**Why each dependency is there:**

| Dependency | What it gives us |
|---|---|
| spring-boot-starter-web | REST controllers and an embedded Tomcat server |
| spring-boot-starter-validation | `@NotBlank`, `@Email` on request bodies |
| spring-boot-starter-security + oauth2-resource-server | Checks the JWT on every request, and a `JwtEncoder` to create tokens at login. No separate JWT library needed. |
| spring-boot-starter-data-jpa | Hibernate 6, which has `@TenantId` |
| postgresql, flyway-core, flyway-database-postgresql | Database driver and versioned migrations |
| spring-modulith-starter-core | Enforces module boundaries (see below) |
| springdoc-openapi | Swagger UI and the OpenAPI file the web and mobile apps will generate clients from |
| spring-boot-starter-actuator | `/actuator/health` for Azure and monitoring |
| lombok | Generates getters and constructors |
| Testcontainers | Starts a real PostgreSQL in Docker for tests, because RLS can only be proven on real Postgres |

**The Maven wrapper** pins the Maven version inside the repo. Everyone, including CI, builds
with the same Maven without installing it.

**Modules (Spring Modulith).** Each folder directly under `com.corehr.hrms` is a module:

```
platform/   tenants and the tenancy plumbing     (public: TenantContext, TenantDirectory, TenantInfo)
auth/       login, JWT, security config
employee/   employee master
```

A module's top-level package is its public API. Its `internal` package is private.
`ModularityTest` fails the build if, say, the leave module someday uses the employee repository
directly. That discipline is what lets you split a module into its own service later.

## Step 2: the first Flyway migration

**Where:** `backend/src/main/resources/db/migration/V1__tenant_employee_app_user.sql`

Flyway runs every `V<n>__*.sql` file once, in order, and records it in `flyway_schema_history`.
Database changes get versioned and reviewed like code. **Never edit a migration that has already
run anywhere**; add `V2__...` instead.

Things worth noticing in V1:

- Every business table has `tenant_id uuid not null`. Only `tenant` itself doesn't.
- `employee_code` is unique **per tenant** (`unique (tenant_id, employee_code)`), so two companies
  can both have an `EMP001`.
- `app_user` links to its employee with a **composite** foreign key `(tenant_id, employee_id)`.
  A plain foreign key on `employee_id` would let an Acme login point at a Globex employee.
- Passwords are stored as bcrypt hashes, never the password.

**Demo data** (`db/demo/R__demo_tenants.sql`) is loaded only in the `dev` profile. `R__` means
repeatable: Flyway re-runs it whenever the file changes.

## Step 3: JWT login

**Where:** `auth/internal/AuthService.java`, `TokenService.java`, `JwtConfig.java`

`POST /api/v1/auth/login` with `{companyCode, email, password}`:

1. Find the company by code. (The web app will later take it from the subdomain,
   `acme.yourhr.com`; the mobile app asks for the code once and stores it.)
2. Set `TenantContext` to that company, *then* look the email up. The search is restricted to
   that company by the same two locks as everything else.
3. Check the password with bcrypt.
4. Issue a JWT signed with HMAC-SHA256, valid 15 minutes, containing `sub` (user id),
   `tenant_id`, `tenant_code`, `employee_id` and `roles`.

Two small security habits are already in place:

- **Every failure looks the same** (unknown company, unknown email, wrong password): one 401 with
  code `INVALID_CREDENTIALS`. Different messages would let someone probe which companies and
  emails exist.
- **Same timing:** for an unknown user we still run bcrypt on a dummy hash, so response time
  doesn't give it away either.

A JWT is just base64 text plus a signature. Anyone can read it (paste one into jwt.io), but
nobody can change it without the secret. `editingTenantIdInsideTheTokenBreaksTheSignature`
proves that: a token with `tenant_id` rewritten to Globex is rejected with 401.

Why one shared secret (HS256) for now: this one app both creates and checks tokens. When the
auth server is split out (Keycloak or Spring Authorization Server, an open decision in the
spec), switch to RS256 so this app only needs a public key. Nothing else changes.

## Step 4: tenant filter, TenantContext and Hibernate `@TenantId` (lock 1)

**Where:** `platform/TenantContext.java`, `auth/internal/TenantContextFilter.java`,
`platform/internal/TenantIdentifierResolver.java`, the `@TenantId` field in `Employee` and `AppUser`.

- `TenantContextFilter` runs right after Spring Security verified the token and copies
  `tenant_id` into `TenantContext` (a ThreadLocal), and **always clears it** in `finally`.
  Server threads are reused, and the next request on that thread may be another company's.
- `TenantIdentifierResolver` hands that tenant to Hibernate. Because the entities have
  `@TenantId`, Hibernate adds `tenant_id = ?` to every query and fills it in on every insert.
  Repository code never mentions tenants, so nobody can forget.
- With no tenant set, the resolver returns an all-zero UUID that matches nothing:
  **failing closed** (no data) instead of open (all data).

## Step 5: PostgreSQL row-level security (lock 2)

**Where:** the RLS section at the bottom of `V1__...sql`, and
`platform/internal/TenantAwareTransactionManager.java`

Lock 1 lives in Java, so a bug in Java can bypass it (for example a hand-written native SQL
query). Lock 2 lives in the database:

```sql
ALTER TABLE employee ENABLE ROW LEVEL SECURITY;
ALTER TABLE employee FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON employee
    USING      (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid);
```

`TenantAwareTransactionManager` runs `select set_config('app.tenant_id', ?, true)` at the start
of **every** transaction. That's the function form of `SET LOCAL`:

- It takes a bind parameter (`?`), so there's no string concatenation and no SQL injection.
- `true` = local to the transaction, so the value vanishes at commit. A pooled connection reused
  for the next request starts clean (`tenantSettingEndsWithTheTransaction` proves this).

### The database role trap (important)

PostgreSQL **skips RLS for superusers, for roles with `BYPASSRLS`, and for the table owner**
(unless the table has `FORCE`). If the app connected as `postgres`, every policy above would
silently do nothing, and tests might still pass for the wrong reason.

So there are two roles (`docker/postgres/init/01-roles.sql`):

| Role | Used by | Can do |
|---|---|---|
| `hrms_owner` | Flyway | Owns the tables, runs migrations |
| `hrms_app` | the running application | Select/insert/update/delete rows; read-only on `tenant`; no DDL; not superuser; no BYPASSRLS |

`application.yml` connects the datasource as `hrms_app` and Flyway as `hrms_owner`. The test
`appRoleIsSubjectToRls` fails the build if the app role ever becomes a superuser or gets BYPASSRLS.
In Azure you create these two roles once per database, with passwords from Key Vault.

### A lesson the tests taught while building this

The first test run failed: login returned 401 for correct passwords. The cause was
`findByEmailIgnoreCase`. Spring Data makes its built-in methods (`findById`, `findAll`)
transactional, but **not your own query methods**. With no transaction, `app.tenant_id` was
never set, and RLS returned zero rows. The fix is `@Transactional(readOnly = true)` on every
repository interface. Notice the failure mode: the lock failed *closed* (no data), not open.
That's exactly what you want from a security layer.

## Step 6: prove it with tests

**Where:** `backend/src/test/java/com/corehr/hrms/`

| Test class | Proves |
|---|---|
| `TenantIsolationTest` | End to end over HTTP: Acme gets 404 for Globex's employee; lists and search show only own company; login failures look identical; no token or a tampered token gets 401 |
| `RowLevelSecurityTest` | The database lock alone, with plain JDBC: no tenant set → no rows; tenant set → only that tenant's rows even without a WHERE clause; inserting a row for another tenant fails; the setting ends with the transaction; the app role is subject to RLS |
| `HibernateTenantFilterTest` | The application lock alone: connects as the superuser (RLS off) and Acme still only sees Acme |
| `ModularityTest` | Module boundaries hold |

Each lock is tested on its own, so a regression in one can't hide behind the other.
From now on, **every new endpoint gets a "tenant A asks for tenant B's ID → 404" test** in
`TenantIsolationTest`. The spec calls this suite non-negotiable; this is its first version.

`.github/workflows/backend.yml` runs all of this on every push once the repo is on GitHub.

---

## Not in Sprint 0 on purpose

These come in Sprint 1, on top of this foundation:

- Refresh tokens (rotated, revocable), logout, forgot-password by OTP email
- Lockout after 5 failed logins; optional 2FA for HR and admin roles
- Permissions (`LEAVE_APPROVE`, ...) instead of checking role names; manager scope = own reports
- Audit log, tenant onboarding from the platform console, org setup
- Checking on each request that the token's tenant is still active (today a suspended tenant's
  tokens keep working until they expire, at most 15 minutes)
- Redis is running in docker-compose but nothing uses it yet

One technical note: `pom.xml` loads Mockito as a Java agent for tests. From JDK 21 the JVM
warns about tools that attach themselves at runtime, and in some environments that attach
fails outright; loading it up front is Mockito's recommended setup.

## Try it yourself

1. Log in as Asha (Acme) in Swagger UI, copy the token, click **Authorize**, and call
   `GET /api/v1/employees`. Then try `GET /api/v1/employees/b0000000-0000-0000-0000-0000000000e1`
   (Rahul at Globex). You'll get 404.
2. Paste the token into https://jwt.io and read the claims. Change `tenant_id` there and use the
   edited token: 401.
3. In psql, connect as `hrms_app` (`psql -h localhost -U hrms_app hrms`, password `hrms_app_dev`)
   and run `select * from employee;` → 0 rows. Then:
   ```sql
   begin;
   select set_config('app.tenant_id', 'a0000000-0000-0000-0000-000000000001', true);
   select employee_code, first_name from employee;   -- only Acme
   commit;
   select count(*) from employee;                     -- 0 again
   ```
4. Break it on purpose: remove `@Transactional(readOnly = true)` from `AppUserRepository` and
   run the tests. Every login now fails. Work out why from the step 5 lesson, then put it back.
