# Vehicle maintenance verification

Maintenance records store service date, type, cost, workshop and notes. Admins can view paginated history for a vehicle and create, edit, complete, cancel or delete records as allowed by their state.

- Routes are restricted to the account identified by the existing `APP_ADMIN_EMAIL` setting. An unset admin email leaves the routes unavailable.
- New schedules reject dates before today in Dhaka. The scheduler runs at 00:05 Asia/Dhaka and starts at most one due record per available vehicle.
- The existing vehicle status enum and schema are reused. Flyway V7 creates the maintenance table. PostgreSQL reports `maintenance_records_vehicle_id_fkey`, which is mapped to HTTP 409 when deleting a vehicle with history.
- History accepts sorting by `maintenanceDate`, `cost`, `status`, `type`, and `createdAt`.

## Test results

| Run | Unit | Integration | Outcome |
| --- | ---: | ---: | --- |
| Maintenance API and initial scheduler coverage | 59 | 9 | Passed |
| Final suite with PostgreSQL-backed scheduler coverage | 59 | 10 | Passed |

Maven used only local `stark_vms_test`. The full suite includes the previous OCR and document tests. Raw Maven, Surefire, and Failsafe outputs are stored separately for each run. The repository contains this sanitized summary.

Before release, confirm production has the intended administrator configured through `APP_ADMIN_EMAIL` and an account that can sign in.
