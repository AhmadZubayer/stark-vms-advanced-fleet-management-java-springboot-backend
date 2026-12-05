# Flutter fleet integration

The finalize-1 branch adds `GET /api/dashboard`, `GET /api/documents`, `GET /api/maintenance` and `GET /api/vehicles/{vehicleId}/driver`. The vehicle maintenance API also accepts completed historical work at `POST /api/vehicles/{vehicleId}/maintenance/completed`. Scheduled work keeps its existing date rules. Browser CORS allows PATCH for status and maintenance actions.

Document lists and counts include only the signed-in owner's active files. Expiry warnings include today through 30 days from today in Dhaka. Flyway V9 accepts the Other document type and adds an owner/expiry index. Existing migrations retain their checksums.

Backend verification passed 63 unit tests and 15 integration tests against isolated local PostgreSQL. Chrome signed in through Flutter, loaded the live fleet screens, and exercised browser-origin requests for vehicle search/status, PDF scan/upload/signed download, expiry, maintenance history and completion, driver CRUD and reassignment, and dashboard totals. The browser used an isolated storage fixture. The frontend requires the appropriate configured admin account for fleet-wide maintenance, assignment, driver and dashboard operations.

## OCR and expiry alerts

Flyway V10 raises the per-file document limit to 5 MB. The backend, Flutter and the configured private bucket use the same limit. The multipart request limit is 6 MB. Registration certificates, tax tokens, insurance and fitness certificates pass the selected type to OCR before the user reviews and confirms the suggestions.

The Alerts page lists expired documents and documents due today through the next 30 days in Dhaka. Records with no expiry are excluded.

Final verification passed 63 backend unit tests, 19 backend integration tests and 8 Flutter tests. The integration suite processed real OCR samples and accepted an exact 5 MB PDF for each of the four document types. The running local development backend also returned the expected OCR suggestions for all four samples and served the alert list from `stark_vms`, where Flyway V10 was verified.

## Multi-document review

The Flutter panel selects a vehicle and one file per document type, then processes each file through `POST /api/vehicles/{vehicleId}/documents/scan`. OCR suggestions stay in the panel for review or editing. The file is stored only after confirmation. Each save has an optional upload ID scoped to the vehicle and owner, so retries return the same saved document and can resume a pending upload. Earlier single-file API clients remain supported.

Verification passed 64 backend unit tests, 20 backend integration tests and 11 Flutter tests, including the in-panel flow and a partial upload failure.
