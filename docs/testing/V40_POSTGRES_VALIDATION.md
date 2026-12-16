# V40 PostgreSQL Validation Procedure

V40 adds `orders.created_at` and backfills from `order_activities.activity_at`, a timezone-less `TIMESTAMP` in V14. V40 interprets those values as UTC. On 2026-12-16, the user authorized proceeding with this UTC assumption based on the implementation and automated test confidence; any historical discrepancies found during rollout or later operation should be investigated and recorded. This authorization does not alter V40's SQL. The PostgreSQL type alone does not establish the historical timezone.

## 1. Verify the historical timezone first

When available, use read-only access to the source environment and record:

1. The PostgreSQL server/session timezone (`SHOW TIME ZONE;`) and any role/database overrides.
2. The application/JVM timezone in effect when the `CREATED` activities were written, including deployment/profile configuration and runtime settings.
3. A comparison of several known `CREATED` activity timestamps against independent creation event timestamps (deployment/application logs or another trusted UTC source), including rows written across any timezone/configuration changes.
4. Whether the activity population spans multiple timezone conventions. If it does, establish a per-row trustworthy conversion source or stop; do not choose one global offset by assumption.

Record the evidence and conversion assumption in the release/change record. If evidence is unavailable, note that UTC was accepted for this rollout and investigate any discrepancies against independent timestamps. Do not repair discrepancies by deriving `created_at` from `order_date`.

## 2. Create an isolated PostgreSQL validation database

Use Docker Desktop and `psql`. Replace `<PG_MAJOR>` with the same PostgreSQL major version used by the target environment. These credentials and the database are disposable test data only.

```powershell
docker run --detach --rm --name order-manager-v40-check `
  --env POSTGRES_DB=order_manager_v40_check `
  --env POSTGRES_USER=v40check `
  --env POSTGRES_PASSWORD=throwaway-v40-check `
  --publish 55439:5432 postgres:<PG_MAJOR>

$env:PGPASSWORD = 'throwaway-v40-check'
psql --host localhost --port 55439 --username v40check --dbname order_manager_v40_check `
  --command 'SHOW server_version; SHOW TIME ZONE;'
```

Never point this procedure at a shared, development, staging, or production database. Confirm the host, port, database, and user before each migration command.

## 3. Apply the schema only through V39

From the repository root, run Flyway against the disposable database with the migration directory mounted read-only. The target prevents V40 from running during setup:

```powershell
$migrationPath = (Resolve-Path 'src/main/resources/db/migration').Path
docker run --rm --volume "${migrationPath}:/flyway/sql:ro" flyway/flyway:<FLYWAY_VERSION> `
  -url=jdbc:postgresql://host.docker.internal:55439/order_manager_v40_check `
  -user=v40check -password=throwaway-v40-check -target=39 migrate
```

Use the Flyway version and PostgreSQL support modules compatible with this repository. Confirm `flyway_schema_history` ends at version 39 and that `orders.created_at` is absent before seeding fixtures.

## 4. Seed controlled migration fixtures

Run the fixture script below against the empty disposable schema. It inserts two companies and three orders (two in company A, one in company B) with activity rows covering duplicates, a foreign-company match, and a missing creation activity. Keep all timestamps timezone-less literals so the expected conversion can be checked explicitly against the verified zone from Step 1.

```sql
-- From the repository root:
-- psql --host localhost --port 55439 --username v40check --dbname order_manager_v40_check --file docs/testing/v40-fixtures.sql
```

See [`v40-fixtures.sql`](v40-fixtures.sql). It prints generated order IDs after seeding.

`order_activities` requires `activity_type`, `actor_username`, and `company_id`; `order_id` is intentionally not a foreign key. Supply `activity_at` as a literal `TIMESTAMP WITHOUT TIME ZONE` and `actor_username` as a synthetic value.

## 5. Apply V40 only in the disposable database and assert results

After reviewing the available timezone evidence and the accepted UTC assumption from Step 1, migrate the disposable database:

```powershell
docker run --rm --volume "${migrationPath}:/flyway/sql:ro" flyway/flyway:<FLYWAY_VERSION> `
  -url=jdbc:postgresql://host.docker.internal:55439/order_manager_v40_check `
  -user=v40check -password=throwaway-v40-check migrate
```

Check the exact values and invariants:

```sql
SELECT o.id, o.company_id, o.created_at
FROM orders o
ORDER BY o.company_id, o.id;

-- Must return zero rows: every non-null value agrees with the earliest same-company CREATED activity
-- interpreted in the verified timezone; no cross-company activity is used.
SELECT o.id
FROM orders o
WHERE o.created_at IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM order_activities a
      WHERE a.order_id = o.id
        AND a.company_id = o.company_id
        AND a.activity_type = 'CREATED'
        AND o.created_at = (SELECT MIN(a2.activity_at) AT TIME ZONE 'UTC'
                            FROM order_activities a2
                            WHERE a2.order_id = o.id
                              AND a2.company_id = o.company_id
                              AND a2.activity_type = 'CREATED')
  );
```

The assertion's `AT TIME ZONE` zone must match the UTC conversion represented in V40. If evidence identifies a different or mixed historical timezone, record and investigate that discrepancy before changing V40; revise the conversion only from verified evidence and revalidate it. Confirm the unmatched fixture remains NULL and the duplicate fixture uses the earliest activity.

## 6. Cleanup and evidence

Capture the migration version, PostgreSQL/Flyway versions, timezone evidence, fixture query results, and pass/fail outcome. Stop and remove only the named disposable container:

```powershell
docker stop order-manager-v40-check
Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
```

Do not run this procedure against a non-disposable database.
