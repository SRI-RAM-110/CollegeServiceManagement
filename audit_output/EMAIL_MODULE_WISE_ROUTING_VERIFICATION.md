# Email Module-Wise Routing Verification (Read-Only)

**Project:** NEC College Department Services Management System  
**Date:** 2026-12-05  

---

## 1. Module-Wise Account Routing & Gap Analysis

| Module | Intended Recipients | Actual Atlas Resolution | Status / Gaps |
|---|---|---|---|
| **Seminar** | Requester, AO (`ao`), Hall Coordinator (`SH-1`–`SH-5`, `TH-1`), Dept HOD (CC on approval/rejection/cancel/reschedule), Seminar Technician, Electrician, Generator Operator, Inspection Report recipients | Requester (`userId`), `ao` (`userId="ao"`), Hall Coordinators via `assignedHallIds` fallback (`csehod`, `ecehod`, `seminarcoordinator5`, `viceprincipal`, `PHARM001`), 9 Dept HODs, 5 Hall Technicians, Electrician (`bvchsubbarao` + synthetic `electrician_user`), Generator Operator (`ravurisrinu28` + synthetic `gen_operator`). | **Partial:** `ADMIN`-dept bookings log `SKIPPED_NO_RECIPIENTS` for `DEPARTMENT_HOD`; synthetic `electrician_user` & `gen_operator` also match role broadcasts. |
| **Accommodation & Hostel** | Requester, AO (`ao`), Boys Hostel Admin (`hodeee`), Girls Hostel Admin (`moturi`), Guest House (`ao`), Dept HOD (CC) | `hodeee` (`BOYS_HOSTEL_ADMIN`), `moturi` (`GIRLS_HOSTEL_ADMIN`), `ao` (`userId="ao"`). | **Correctly Routed** in code/Atlas; `moturi` has `NO_HISTORICAL_RECORD` in `email_logs`. |
| **Transport** | Requester, AO (`ao`), `TRANSPORT_ADMIN`, Assigned `DRIVER` | `TRANSPORT_ADMIN` resolves to `ao` **AND** synthetic `mod_user@nrtec.edu`. `DRIVER`: **0 users** in Atlas & all 5 `vehicles` have `driverUserId: null` (falls back to `ao`). | **Gap:** Synthetic `mod_user` receives `TRANSPORT_ADMIN` emails; `DRIVER` role/mapping missing. |
| **Stationery** | Requester, `STATIONERY_ADMIN` (`ao`) | `STATIONERY_ADMIN` resolves exclusively to `ao@nrtec.in`. CC is intentionally disabled for `Stationery`. | **Correctly Routed** (no historical `email_logs` yet). |
| **Meals** | Requester, `MEALS_ADMIN` (`ao`), `CANTEEN_INCHARGE` (or AO fallback) | `MEALS_ADMIN` resolves exclusively to `ao@nrtec.in`. `CANTEEN_INCHARGE`: **0 users** in Atlas (falls back to `ao`). | **Gap:** `CANTEEN_INCHARGE` missing in Atlas (fallback works). |
| **Maintenance (Electrical)** | Reporter, Assigned Electrician, `AO_ADMIN` (`ao`) | Reporter (`userId`), Assigned Electrician (`userId`), `ao` (`userId="ao"`). | **Correctly Routed** when `userId` is specified; role-only `ELECTRICIAN` broadcasts include `electrician_user`. |
| **Auth & Admin** | Password Reset (`AuthService.forgotPassword`), User lifecycle (`AdminUserService`) | Password reset implemented (`Authentication` in `email_logs`: 1 `SENT`, 3 `SMTP_ACCEPTED`). User creation/role/activation emails **not implemented**. | **Partial** (`AUTH-01` verified; `AUTH-02` not implemented). |
| **General / Announcements** | In-app/Push to `"ALL"` or dept | `AnnouncementController` now defaults `sendEmail=false` (SEC-02). | **Correctly Configured** (browser/push preserved; bulk email prevented). |

---

## 2. Specific Gap Investigation (Task 5)

1. **`ao` lacks `AO_ADMIN`:** Confirmed in Atlas (`role="DEPARTMENT_USER"`, `servicePermissions=["TRANSPORT_ADMIN","STATIONERY_ADMIN","MEALS_ADMIN"]`). Calls with `recipientUserId="ao"` succeed; calls with `recipientRole="AO_ADMIN", recipientUserId=null` return 0 recipients. **Intended authorized account:** `ao` (`a*@nrtec.in`).
2. **Synthetic test accounts:** `ALL` broadcasts now exclude them (Phase 2), but role-targeted broadcasts (`TRANSPORT_ADMIN`, `ELECTRICIAN`, `GENERATOR_OPERATOR`, `SEMINAR_ADMIN`, `AO_ADMIN`) still include `mod_user`, `electrician_user`, `gen_operator`, `ao_user`, `super_ao_user`, `ao_seminar_admin`, `creator_user`, `creator_seminar_user` because they are `active: true` in Atlas.
3. **No `DRIVER` accounts & `driverUserId: null` on all 5 vehicles (`V-01`..`V-05`):** Confirmed; `TransportService` falls back to `ao`.
4. **No `CANTEEN_INCHARGE` accounts:** Confirmed; `MealService` falls back to `ao`.
5. **`ADMIN` dept has no `DEPARTMENT_HOD`:** Confirmed; causes 6 `SKIPPED_NO_RECIPIENTS` logs on `AO-SEM-0039`..`0044`.
6. **Seminar coordinator fallback:** All 6 `seminar_halls` have `coordinatorUserId: null` and `coordinatorIds: null`; `SeminarService.getCoordinatorUserIdsForHall` resolves via `User.assignedHallIds`.
