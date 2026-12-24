# Test report

**Formal testing has not started.** The only automated tests are unit tests for the schedule builder and routine generator (`mvn test`).

## What has been checked so far
- CI builds the backend, web app, mobile type check and Docker images.
- One-off API scripts against a local PostgreSQL, with stand-ins for AI, email, push, payment and connected services.
- Every web page present on 2026-12-24 before the later batches was opened in headless Chromium at two widths.
- Mobile: type check and bundling only.

Per-feature evidence is in the status column of `IMPLEMENTATION_STATUS.md`.

## Not checked
Real outside services, a device or emulator, PowerShell scripts, offline behaviour in a browser, accessibility, security, performance, leap years, time zone changes, and most buttons and forms.
