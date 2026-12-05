# Vehicle document management verification

The backend supports authenticated scanning, review and confirmed submission, owner-scoped retrieval and updates, signed downloads, and deletion. PDFBox extracts embedded text and renders scanned PDF pages for Tesseract. OCR supports English and Bengali. PostgreSQL stores metadata and lifecycle state. The storage interface lets the application select a provider without coupling document logic to Supabase.

## Recorded test runs

| Run | Unit | Integration | Outcome |
| --- | ---: | ---: | --- |
| Document lifecycle and migration | 50 | 3 | Passed |
| Real Tesseract smoke test and signed URL contract | 51 | 4 | Passed |
| Initial OpenAPI verification | 51 | 4 | Two integration failures (route placeholder and local OCR executable path) |
| Corrected Swagger contract and installed Tesseract | 51 | 4 | Passed |
| Combined feature and main test suites | 52 | 6 | Passed |
| Final file validation, image OCR, and both PDF paths | 55 | 6 | Passed |

Maven verified against local `stark_vms_test`. Flyway applied V6 there. Supabase requests used test doubles. Each run saved its Maven log and Surefire and Failsafe reports in a separate local directory. Existing reports remain available. The summary is suitable for version control. Raw logs and environment files stay local.

## Swagger smoke test

Open `/docs` in a disposable deployment, authenticate, and use a test vehicle.

1. Send a sample PDF, JPG, or PNG to `POST /api/documents/scan` and check the extracted fields.
2. Submit the file and the reviewed JSON metadata to `POST /api/vehicles/{vehicleId}/documents`. Send `metadata` as `application/json`. Expect 201.
3. List and fetch the document, update the metadata with its current `version`, and request the signed download. Confirm the URL opens the test file and that a second account receives 404.
4. Delete the document, then confirm the metadata and private storage object are gone.

## Release checks

- GitHub Actions runs Maven against its own PostgreSQL and builds the Docker image to check both OCR language packs.
- The Vercel production environment is missing the Supabase Storage settings. Before production promotion, configure `SUPABASE_URL`, `SUPABASE_SECRET_KEY`, and the private bucket selected by `SUPABASE_STORAGE_BUCKET` (default `vehicle-documents`). Verify upload, signed download, and deletion using disposable storage and test data.
- Limits are enforced per application instance. The cleanup task retries interrupted storage operations while an application instance is running.
