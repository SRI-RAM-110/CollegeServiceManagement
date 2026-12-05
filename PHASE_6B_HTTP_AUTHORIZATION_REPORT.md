# Phase 6B: Backend HTTP Authorization Verification Report

**Project:** NEC College Department Services Management System  
**Environment:** Local isolated Spring Boot + `collegeservices_test` (`127.0.0.1:27017`), `isolated-test` profile, `MockMvc` with full Spring Security filter chain (`SecurityConfig` + `JwtAuthenticationFilter` + `@PreAuthorize`).

---

## 1. HTTP Filter-Chain & Phase 4 Security Verification

| Category | Verified Behavior (Live HTTP / `MockMvc`) | Evidence | Status |
|---|---|---|---|
| **1. Test-email endpoint (`AO_ADMIN` only)** | Unauthenticated `POST /api/notifications/test-email` -> `4xx`; `DEPARTMENT_USER` (`CSE001`) -> `403 Forbidden`; `AO_ADMIN` (`AO001`) -> `200 OK` with `DISABLED_IN_ISOLATED_TEST` (no SMTP). | `Phase6HttpAuthorizationAndExportTest.testTestEmailEndpointHttpAuthorization` | **PASS** |
| **2. Hostel & Guest House authorization** | `BOYS_HOSTEL_ADMIN` / `GIRLS_HOSTEL_ADMIN` denied Guest House & cross-hostel cancel/reschedule; `ACCOMMODATION_ADMIN` / `AO_ADMIN` permitted; `@PreAuthorize` verified. | `Phase4SecurityRemediationTest` (2a–2d, 3) | **PASS** |
| **3. Push unsubscribe ownership** | Authenticated attacker `POST /api/push/unsubscribe` with owner's endpoint cannot delete owner's `PushSubscription` (`push_subscriptions` record remains intact). | `Phase6HttpAuthorizationAndExportTest.testPushUnsubscribeHttpOwnership` | **PASS** |
| **4. ReportService scope enforcement** | Pure `DEPARTMENT_HOD` attempting `filter.setDepartment("ECE")` receives only `CSE` records; service admins restricted to own service; hostel-only admin restricted. | `Phase6HttpAuthorizationAndExportTest`, `Phase4SecurityRemediationTest` (5a–5c) | **PASS** |
| **5. Self-approval prevention** | `SEMINAR_COORDINATOR` blocked from approving own booking even on assigned hall. | `Phase4SecurityRemediationTest` (7), `AdminSelfApprovalTest` | **PASS** |
| **6. Seminar coordinator hall isolation** | Multi-role `DEPARTMENT_HOD + SEMINAR_COORDINATOR` assigned to `SH-1` sees zero `SH-2` bookings in `/api/reports/data`; `getBookedSlots` restricted to assigned halls. | `Phase6HttpAuthorizationAndExportTest.testMultiRoleCoordinatorHallIsolationInReports`, `Phase4SecurityRemediationTest` (6a) | **PASS** |
| **7. Guest House creation & approval** | Guest House requests permitted for departments and routed to `ACCOMMODATION_ADMIN`/`AO_ADMIN` (denied to hostel-only wardens). | `Phase4SecurityRemediationTest` (2a, 3) | **PASS** |
| **8. Inspection hall alias normalization** | `User.isAssignedToHall` normalizes hall aliases across inspection endpoints. | `Phase4SecurityRemediationTest` (6b) | **PASS** |
| **JWT, CORS & Error Handling** | Invalid JWT rejected (`4xx`) with no MongoDB/stack-trace leakage; trusted `http://localhost:5173` CORS preflight `200 OK`, untrusted origin `403 Forbidden`. | `Phase6HttpAuthorizationAndExportTest` (`testUnauthenticatedAndInvalidJwt`, `testCorsPolicy`), `CorsSecurityHardeningTest`, `JwtSecretEnforcementTest` | **PASS** |

---

## 2. Policy & Role Decisions (Part 7)

### 7.1 Multi-Role HOD Reporting (`csehod`, `hodeee`)
- **Current Behavior (Policy A — Preserved):** `ReportService` treats users with `SEMINAR_COORDINATOR` or service-admin roles (`ACCOMMODATION_ADMIN`, `BOYS_HOSTEL_ADMIN`, etc.) as service/hall-scoped rather than department-scoped (`isDeptUser = !isAO && !isServiceAdmin && !isSemCoord`). Thus `csehod` (`DEPARTMENT_HOD + SEMINAR_COORDINATOR`) is scoped to assigned halls, and `hodeee` (`DEPARTMENT_HOD + ACCOMMODATION_ADMIN + BOYS_HOSTEL_ADMIN`) is scoped to accommodation/hostel.
- **Limitation:** Multi-role HODs cannot view their own department's requests across the other 4 services unless Policy B (union of own-department across all 5 services + assigned hall/hostel scope) is approved.
- **Status:** **BLOCKED** (awaiting project owner policy approval; existing Policy A preserved; regression tests confirm zero cross-department leakage for `DEPARTMENT_HOD` and zero cross-hall leakage for `SEMINAR_COORDINATOR`).

### 7.2 AO Administrator Role (`ao@nrtec.in`)
- **Status:** **BLOCKED** (awaiting owner confirmation of which authoritative account should hold `AO_ADMIN`; no production roles were modified).
