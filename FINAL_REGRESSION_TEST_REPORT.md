# Final Regression Test Report

**Project:** NEC College Department Services Management System  
**Date:** `2026-12-05`  
**Note:** Earlier unsafe runs (`task-141`, `task-168`) are **not** used as regression proof. All backend results below are from the newly executed `isolated-test` run (`task-372`) against local `127.0.0.1:27017` (`collegeservices_test`) with zero exclusions.

---

## 1. Backend Full Suite (`cd backend; mvn test`, `task-372`)

- **Active Profile:** `isolated-test` (via `pom.xml` Surefire default)
- **Database:** Local `collegeservices_test` (`127.0.0.1:27017`)
- **External Communications:** Disabled (`EmailService`, `PushService`, `FcmService` all initialized in disabled/isolated mode)
- **Result:** **`BUILD SUCCESS`** in `34.055s`
  - **Total Tests Run:** `487`
  - **Failures:** `0`
  - **Errors:** `0`
  - **Skipped:** `3` (intentionally guarded non-isolated checks: `AtlasVerificationTest` `@Disabled`, `AtlasReadOnlyConnectivityTest` `Assumptions.assumeFalse` in `isolated-test`, `SingleRealEmailSmokeTest` `@Disabled`)
  - **Executed & Passed:** `484 / 484` across unit tests, `@SpringBootTest` integration tests (`CollegeServicesApplicationTests`: `39/39`, `ElectricalIssueLifecycleEndToEndAuditTest`: `4/4`, `ResourceManagementIntegrationVerificationTest`: `11/11`, `AtlasAuthenticationEndpointVerificationTest`: `2/2`), HTTP authorization & export tests (`Phase6HttpAuthorizationAndExportTest`: `6/6`), and Phase 4 security remediation tests (`Phase4SecurityRemediationTest`: `13/13`).

---

## 2. Frontend Lint, Production Build & Browser Checks (`task-423`, `task-416`)

- **Frontend Lint (`npm run lint` / `oxlint`):** Exited `0` (`0` errors; `271` pre-existing warnings across 74 files).
- **Frontend Production Build (`npm run build` / `vite build`):** Exited `0` (`2014` modules transformed, built `dist/` in `1.99s`).
- **Browser E2E (`e2e_isolated.cjs`):** `CSE001` login, `/dashboard`, `/reports`, mobile `375x812`, light theme, `0` failed requests, `0` console errors.
- **Seminar Inspection Regression (`regression_audit.cjs`):** 15 Pre-Event + 9 Post-Event checkpoints, remarks, maintenance toggles, view-mode reopen, `0` console errors.
