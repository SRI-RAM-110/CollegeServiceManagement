# Phase 6D: Report Export & Data Scope Security Report

**Project:** NEC College Department Services Management System  
**Endpoints Audited:** `POST /api/reports/data`, `POST /api/reports/export/pdf`, `POST /api/reports/export/excel`, `GET /api/reports/permissions`.

---

## 1. Export Scope Verification Results

- **JSON (`POST /api/reports/data`):** Enforces `ReportService.generateReportData(filter, user)` — `DEPARTMENT_HOD` (`HTTP_CSE_HOD`) querying `department="ECE"` receives only `CSE` records (`HTTP-CSE-BK-1` present, `HTTP-ECE-BK-1` absent).
- **PDF (`POST /api/reports/export/pdf`):** Uses the same `generateReportData(filter, user)` pipeline and returns valid `%PDF-` binary output (`>100` bytes, `200 OK`) for authorized users.
- **Excel (`POST /api/reports/export/excel`):** Uses the same `generateReportData(filter, user)` pipeline and returns valid OOXML (`PK`) `.xlsx` output (`>100` bytes, `200 OK`).
- **Service Admin & Coordinator Isolation:** Verified by `Phase4SecurityRemediationTest` (5a–5c) and `Phase6HttpAuthorizationAndExportTest`:
  - `SEMINAR_ADMIN` sees only Seminar Hall records across JSON, PDF, and Excel.
  - `BOYS_HOSTEL_ADMIN` (without `ACCOMMODATION_ADMIN`) sees only Boys Hostel accommodation records.
  - `SEMINAR_COORDINATOR` assigned to `SH-1` sees zero `SH-2` records.
  - Unauthenticated requests return `4xx` without data leakage.
