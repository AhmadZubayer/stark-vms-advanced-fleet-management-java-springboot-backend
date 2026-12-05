# Vehicle document management

Work on f2-doc-expiry-tracking. Keep updates concise. Apply SOLID where it makes changes easier to test and maintain. Leave unrelated code alone. Preserve migrations, tests, and test results. Include the feature migration, tests, and sanitized verification results in any feature commit or PR.

The flow is scan, review, confirm, then store. Scanning validates files and uses PDFBox or English/Bengali Tesseract. PostgreSQL stores metadata, ownership, and lifecycle state. Private object storage is accessed through DocumentStorage. Keep credentials in environment settings and use isolated PostgreSQL and mocked storage for automated tests.

Implementation and verification status is recorded in docs/vehicle-documents-verification.md.
