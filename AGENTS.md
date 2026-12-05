# Stark VMS backend

Keep updates concise. Apply SOLID where it makes changes easier to test and maintain. Leave unrelated code alone. Preserve migrations, tests, and test results. Include the feature migration, tests, and sanitized verification results in any feature commit or PR.

Current branch: f4-driver-management. Driver CRUD, private files, and vehicle assignment history use the configured administrator account. See docs/driver-management-verification.md for test coverage. Maintenance verification remains in docs/maintenance-verification.md.

The flow is scan, review, confirm, then store. Scanning validates files and uses PDFBox or English/Bengali Tesseract. PostgreSQL stores metadata, ownership, and lifecycle state. Private object storage is accessed through DocumentStorage. Keep credentials in environment settings and use isolated PostgreSQL and mocked storage for automated tests.

See docs/vehicle-documents-verification.md for document management verification.
