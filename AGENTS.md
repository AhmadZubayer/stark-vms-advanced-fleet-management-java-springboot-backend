# Stark VMS backend

Keep updates concise. Apply SOLID where it makes changes easier to test and maintain. Leave unrelated code alone. Preserve migrations, tests, and test results. Include the feature migration, tests, and sanitized verification results in any feature commit or PR.

Current branch: finalize-1. Controllers, DTOs, entities, repositories and services are grouped by feature. The Flutter app uses the fleet dashboard, document directory, maintenance directory and current assignment endpoints. See docs/fleet-integration-verification.md.

The flow is scan, review, confirm, then store. Scanning validates files and uses PDFBox or English/Bengali Tesseract. PostgreSQL stores metadata, ownership, and lifecycle state. Private object storage is accessed through DocumentStorage. Keep credentials in environment settings and use isolated PostgreSQL and mocked storage for automated tests.

See docs/vehicle-documents-verification.md for document management verification.
