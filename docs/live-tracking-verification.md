# Live tracking and sign-in verification

- Maven verify passed against local isolated PostgreSQL database stark_vms_test with a test-only signing key. All 67 unit tests and 21 integration tests passed.
- The tracking migration is included with the backend feature. The integration suite covers tracking endpoints and assignment availability.
- Local sign-in returned an access token lifetime of 36,000 seconds. The JWT expiry and issuance timestamps were 36,000 seconds apart.
- A Chrome smoke test confirmed that a full reload restored the signed-in session on the protected live vehicles page.
