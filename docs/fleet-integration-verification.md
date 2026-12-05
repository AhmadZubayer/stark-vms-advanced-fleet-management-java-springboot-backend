# Flutter fleet integration

The finalize-1 branch adds `GET /api/dashboard`, `GET /api/documents`, `GET /api/maintenance` and `GET /api/vehicles/{vehicleId}/driver`. The vehicle maintenance API also accepts completed historical work at `POST /api/vehicles/{vehicleId}/maintenance/completed`. Scheduled work keeps its existing date rules. Browser CORS allows PATCH for status and maintenance actions.

Document lists and counts include only the signed-in owner's active files. Expiry warnings include today through 30 days from today in Dhaka. Flyway V9 accepts the Other document type and adds an owner/expiry index. Existing migrations retain their checksums.

Backend verification passed 63 unit tests and 15 integration tests against isolated local PostgreSQL. Chrome signed in through Flutter, loaded the live fleet screens, and exercised browser-origin requests for vehicle search/status, PDF scan/upload/signed download, expiry, maintenance history and completion, driver CRUD and reassignment, and dashboard totals. The browser used an isolated storage fixture. The frontend requires the appropriate configured admin account for fleet-wide maintenance, assignment, driver and dashboard operations.
