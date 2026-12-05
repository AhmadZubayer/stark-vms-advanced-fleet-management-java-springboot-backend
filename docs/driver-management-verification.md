# Driver management verification

Driver management and assignment routes use the existing administrator account. Flyway V8 creates driver and assignment tables, links the assigning account to `app_users.user_email`, enforces case-insensitive license uniqueness, and limits active assignments to one per vehicle and per driver.

Assignment changes close the previous record and retain its history. Driver files use the existing private storage bucket and authorized signed downloads. Photos are limited to 2 MB and license or identity PDFs to 5 MB. The servlet rejects files over 5 MB and multipart requests over 6 MB. The separate OCR document validator still limits scans to 3 MB.

## Automated verification

Tests cover driver CRUD, duplicate license handling, administrative access, assignment changes and history, status and license guards, invalid sorting, private uploads and signed downloads, and actual HTTP rejection of oversized multipart uploads.

Final local Maven verification passed 63 unit tests and 14 integration tests. Flyway applied V8 successfully. Both oversized requests returned HTTP 413 with the standard driver error envelope.

Each local Maven run uses only `stark_vms_test` and has its own report directory. The API tests mock private storage. Cleanup failures from the storage provider are logged, with no automatic retry for driver files.
