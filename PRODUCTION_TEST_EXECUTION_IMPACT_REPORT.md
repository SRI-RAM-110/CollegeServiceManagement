# Production Test Execution Impact Report

**Project:** NEC College Department Services Management System  
**Incident:** Unsafe Maven integration test execution (`task-141` & `task-168`)  
**Scope:** Strictly read-only impact reconciliation from preserved Maven logs, Surefire XML/text reports, and test source code. No database writes, restores, or tests were executed during this investigation.

---

## 1. Executive Summary

During backend regression verification, two Maven runs (`task-141`: `mvn test`; `task-168`: `mvn test "-Dtest=!CollegeServicesApplicationTests,!AtlasVerificationTest"`) executed `@SpringBootTest` integration classes under the `default` Spring profile against **production MongoDB Atlas (`collegeservices_db`)** and with **SMTP active (`smtp.gmail.com:587`)**:

- **MongoDB Atlas (`collegeservices_db`):**
  - **Confirmed Modifications & Deletions:** `ElectricalIssueLifecycleEndToEndAuditTest` and `ResourceManagementIntegrationVerificationTest` performed live writes and deletes on `users`, `electrical_issue_requests`, `email_deduplication_claims`, and temporary test documents in `seminar_halls`, `accommodation_rooms`, `vehicles`, `stationery_items`, and `seminar_bookings`.
  - **Test-Only Cleanup vs. Unresolved State:** `ElectricalIssueLifecycleEndToEndAuditTest` deleted the `User` and `ElectricalIssueRequest` IDs it created in `@AfterEach`, whereas `email_deduplication_claims` records created by `EmailDeduplicationService` were **not** cleaned up, and `ResourceManagementIntegrationVerificationTest` called `userRepository.save(u)` (upsert/overwrite) on 6 user IDs (`ao_user`, `creator_user`, `mod_user`, `super_ao_user`, `ao_seminar_admin`, `creator_seminar_user`) without restoring prior values.
  - **Unrelated Production Records:** No evidence was found of modifications to unrelated production records, though exact before/after snapshots in Atlas cannot be verified without read-only administrator inspection.
- **External SMTP Emails:**
  - **Confirmed SMTP Acceptance:** `EmailService` (`LOCAL` provider, `smtp.gmail.com:587`, sender `collegeservice2026@gmail.com`) logged **8 real `[SMTP_ACCEPTED]` events** across `task-141` (6 events) and `task-168` (2 events) during `ElectricalIssueLifecycleEndToEndAuditTest`, including **2 real emails accepted for `ao@nrtec.in`** (`ECE-ELEC-0003` and `ECE-ELEC-0004`) and 6 for synthetic `@test.nec.edu` addresses.
- **Push Notifications:**
  - **No Evidence of Impact:** Both WebPush (VAPID) and Firebase (FCM) were disabled at startup.

---

## 2. Preserved Evidence Inventory

All evidence remains intact and unmodified:
- **Maven Execution Logs:**
  - `task-141.log` (`2026-12-05T16:06:39` – `16:09:14` IST)
  - `task-168.log` (`2026-12-05T16:09:51` – `16:12:00` IST)
- **Surefire XML & Text Reports:** `backend/target/surefire-reports/` (45 `TEST-*.xml` files and corresponding `.txt` / `-output.txt` files).
- **Previous Reports (Preserved Unmodified):**
  - `SEMINAR_INSPECTION_CSS_FIX_REPORT.md`
  - `SEMINAR_INSPECTION_POST_FIX_REGRESSION_REPORT.md`
  - `BACKEND_TEST_EXECUTION_SAFETY_AUDIT.md`

---

## 3. MongoDB Atlas Impact Reconciliation

### 3.1 `users` Collection
- **`ElectricalIssueLifecycleEndToEndAuditTest`:**
  - Created (if absent) 6 synthetic users in `@BeforeEach`: `audit_tech_1`, `audit_tech_2`, `audit_elec_1`, `audit_elec_2`, `audit_ao_admin`, `audit_creator` (`@test.nec.edu`).
  - `@AfterEach` called `userRepository.deleteById(id)` for every `id` in `createdUserIds` (i.e., only users newly created in that run).
  - **Classification:** `CONFIRMED MODIFICATION` (temporary insert) + `CONFIRMED DELETION` (test cleanup in `@AfterEach`); `UNRESOLVED` whether any of these 6 `userId`s already existed before `task-141`.
- **`ResourceManagementIntegrationVerificationTest`:**
  - Called `saveOrUpdateUser(...)` (`userRepository.save(u)`) in `@BeforeEach` for 6 user IDs: `ao_user`, `creator_user`, `mod_user`, `super_ao_user`, `ao_seminar_admin`, `creator_seminar_user` (`<userId>@nrtec.edu`), overwriting `email`, `role`, `roles`, and `active = true`, with **no `@AfterEach` cleanup or restoration**.
  - **Classification:** `CONFIRMED MODIFICATION`; **Restoration Status:** Not restored (`UNRESOLVED` whether any of these 6 `userId`s were pre-existing accounts or test-only fixtures).

### 3.2 `electrical_issue_requests` Collection
- **`ElectricalIssueLifecycleEndToEndAuditTest`:**
  - Inserted and updated `TEST-ELEC-ISOLATION-01`, `TEST-ELEC-AO-01` (reassigned to `audit_elec_2`, status overridden to `IN_PROGRESS`, cancelled), and auto-generated requests `ECE-ELEC-0003` (in `task-141`) and `ECE-ELEC-0004` (in `task-168`).
  - `@AfterEach` called `electricalIssueRepository.deleteById(id)` for all `createdIssueIds`.
  - **Classification:** `CONFIRMED MODIFICATION` + `CONFIRMED DELETION` (test-created records deleted in `@AfterEach`; no restoration of prior sequence counter if an auto-increment counter exists — `UNRESOLVED` for sequence state).

### 3.3 `email_deduplication_claims` Collection
- **`ElectricalIssueLifecycleEndToEndAuditTest` (async `EmailService` / `EmailDeduplicationService`):**
  - Acquired and marked `COMPLETED` claim documents in `email_deduplication_claims` for keys:
    - `TEST-ELEC-AO-01:GENERAL_NOTIFICATION:audit_tech_1@test.nec.edu`
    - `TEST-ELEC-AO-01:GENERAL_NOTIFICATION:audit_elec_2@test.nec.edu`
    - `TEST-ELEC-AO-01:REQUEST_CANCELLED:audit_tech_1@test.nec.edu`
    - `TEST-ELEC-AO-01:REQUEST_CANCELLED:audit_elec_2@test.nec.edu`
    - `ECE-ELEC-0003:GENERAL_NOTIFICATION:ao@nrtec.in` (`task-141`)
    - `ECE-ELEC-0003:GENERAL_NOTIFICATION:audit_tech_1@test.nec.edu` (`task-141`)
    - `ECE-ELEC-0004:GENERAL_NOTIFICATION:ao@nrtec.in` (`task-168`)
    - `ECE-ELEC-0004:GENERAL_NOTIFICATION:audit_tech_1@test.nec.edu` (`task-168`)
  - These claim documents were **not** deleted by `@AfterEach` (evidenced by `task-168.log` rejecting `TEST-ELEC-AO-01` claims as `ALREADY_COMPLETED` from `task-141`).
  - **Classification:** `CONFIRMED MODIFICATION` (persisted until TTL expiration or manual admin review).

### 3.4 Resource & Booking Collections (`ResourceManagementIntegrationVerificationTest`)
- Created, updated, toggled, and deleted test entities (`HALL-TEST-99`, `HALL-REF-99`, `BK-REF-99`, `ROOM-TEST-99`, `VEH-TEST-99`, `ITEM-TEST-99`) in `seminar_halls`, `seminar_bookings`, `accommodation_rooms`, `vehicles`, and `stationery_items`.
- Each test deleted its own synthetic IDs at the end of the test method or `finally` block.
- **Classification:** `CONFIRMED MODIFICATION` + `CONFIRMED DELETION` (self-cleaned synthetic IDs).
- **Unrelated Production Records:** `NO EVIDENCE OF IMPACT` (only hardcoded test IDs and synthetic test users were targeted).

---

## 4. SMTP Impact Reconciliation

All **8** real SMTP-accepted events (excluding Mockito-mocked `EmailServiceTest` / `RenderAppsScriptPdfAttachmentTest` unit tests) occurred during `ElectricalIssueLifecycleEndToEndAuditTest` via `smtp.gmail.com:587` (`sender=collegeservice2026@gmail.com`):

| Run | Timestamp (IST) | Recipient | Subject | Request ID | SMTP MessageId | Status |
|---|---|---|---|---|---|---|
| `task-141` | `2026-12-05T16:08:16.343` | `audit_elec_2@test.nec.edu` | `[NEC Services] Electrical Issue Assigned (EMERGENCY) (TEST-ELEC-AO-01)` | `TEST-ELEC-AO-01` | `<1863069200.13.1796467093764@localhost>` | `CONFIRMED SMTP ACCEPTANCE` |
| `task-141` | `2026-12-05T16:08:16.343` | `audit_tech_1@test.nec.edu` | `[NEC Services] Electrician Reassigned (TEST-ELEC-AO-01)` | `TEST-ELEC-AO-01` | `<2095444260.12.1796467093764@localhost>` | `CONFIRMED SMTP ACCEPTANCE` |
| `task-141` | `2026-12-05T16:08:17.381` | `audit_tech_1@test.nec.edu` | `[NEC Services] Electrical Issue Cancelled (TEST-ELEC-AO-01)` | `TEST-ELEC-AO-01` | `<1932475670.14.1796467095125@localhost>` | `CONFIRMED SMTP ACCEPTANCE` |
| `task-141` | `2026-12-05T16:08:17.766` | `audit_elec_2@test.nec.edu` | `[NEC Services] Electrical Issue Cancelled (TEST-ELEC-AO-01)` | `TEST-ELEC-AO-01` | `<2032993794.15.1796467095451@localhost>` | `CONFIRMED SMTP ACCEPTANCE` |
| `task-141` | `2026-12-05T16:08:29.529` | `ao@nrtec.in` | `[NEC Services] Unassigned Electrical Issue (HIGH) (ECE-ELEC-0003)` | `ECE-ELEC-0003` | `<1008602569.23.1796467107277@localhost>` | `CONFIRMED SMTP ACCEPTANCE` |
| `task-141` | `2026-12-05T16:08:29.747` | `audit_tech_1@test.nec.edu` | `[NEC Services] Electrical Issue Reported (ECE-ELEC-0003)` | `ECE-ELEC-0003` | `<1951487461.22.1796467107183@localhost>` | `CONFIRMED SMTP ACCEPTANCE` |
| `task-168` | `2026-12-05T16:11:22.571` | `ao@nrtec.in` | `[NEC Services] Unassigned Electrical Issue (HIGH) (ECE-ELEC-0004)` | `ECE-ELEC-0004` | `<924364331.6.1796467280048@localhost>` | `CONFIRMED SMTP ACCEPTANCE` |
| `task-168` | `2026-12-05T16:11:22.674` | `audit_tech_1@test.nec.edu` | `[NEC Services] Electrical Issue Reported (ECE-ELEC-0004)` | `ECE-ELEC-0004` | `<874471562.7.1796467280048@localhost>` | `CONFIRMED SMTP ACCEPTANCE` |

*(Note: Downstream inbox delivery beyond Gmail SMTP relay acceptance is not logged by the application and is `UNRESOLVED` without Gmail sent-folder/bounce inspection.)*

---

## 5. Push Notification Verification

- **`PushService`:** Startup logs in both `task-141.log` (line 56) and `task-168.log` (line 54) confirm:  
  `WebPush Service: VAPID private key is not configured. Web push notifications disabled.`
- **`FcmService`:** Startup logs in both `task-141.log` (line 57) and `task-168.log` (line 55) confirm:  
  `FCM Service: No Firebase credentials provided. FCM push notifications disabled.`
- **Classification:** `NO EVIDENCE OF IMPACT` (0 push notifications sent).

---

## 6. Complete Evidence & Classification Table

| Target / Subsystem | Operation / Event | Evidence Source | Classification |
|---|---|---|---|
| `collegeservices_db.users` | Upsert of 6 test users (`ao_user`, `creator_user`, `mod_user`, `super_ao_user`, `ao_seminar_admin`, `creator_seminar_user`) without cleanup | `ResourceManagementIntegrationVerificationTest.java:59-77` | **CONFIRMED MODIFICATION** |
| `collegeservices_db.users` | Pre-test state of those 6 `userId`s and `audit_*` users | No pre-run Atlas snapshot | **UNRESOLVED** |
| `collegeservices_db.users` | `audit_tech_1`, `audit_tech_2`, `audit_elec_1`, `audit_elec_2`, `audit_ao_admin`, `audit_creator` deleted if newly created | `ElectricalIssueLifecycleEndToEndAuditTest.java:83-90` | **CONFIRMED DELETION** |
| `collegeservices_db.electrical_issue_requests` | `TEST-ELEC-ISOLATION-01`, `TEST-ELEC-AO-01`, `ECE-ELEC-0003`, `ECE-ELEC-0004` created & deleted in `@AfterEach` | `task-141.log:691`, `task-168.log:412`, `@AfterEach` | **CONFIRMED MODIFICATION** / **CONFIRMED DELETION** |
| `collegeservices_db.email_deduplication_claims` | 8 claim documents inserted and marked `COMPLETED` (not deleted by `@AfterEach`) | `task-141.log:681-703`, `task-168.log:398-424` | **CONFIRMED MODIFICATION** |
| `collegeservices_db` resource collections | `HALL-TEST-99`, `HALL-REF-99`, `BK-REF-99`, `ROOM-TEST-99`, `VEH-TEST-99`, `ITEM-TEST-99` created & deleted | `ResourceManagementIntegrationVerificationTest.java:176-400` | **CONFIRMED MODIFICATION** / **CONFIRMED DELETION** |
| `collegeservices_db` unrelated records | No writes to any non-test IDs observed in logs or test code | `task-141.log`, `task-168.log`, test sources | **NO EVIDENCE OF IMPACT** |
| SMTP (`ao@nrtec.in`) | 2 real emails accepted (`ECE-ELEC-0003`, `ECE-ELEC-0004`) | `task-141.log:700`, `task-168.log:421` | **CONFIRMED SMTP ACCEPTANCE** |
| SMTP (`@test.nec.edu`) | 6 emails accepted for `audit_tech_1@test.nec.edu` & `audit_elec_2@test.nec.edu` | `task-141.log:683-702`, `task-168.log:423` | **CONFIRMED SMTP ACCEPTANCE** |
| WebPush / FCM | Both services disabled at startup | `task-168.log:54-55` | **NO EVIDENCE OF IMPACT** |

---

## 7. Additional Administrator-Side Evidence Required

To resolve the remaining `UNRESOLVED` items without modifying production data:
1. **MongoDB Atlas Read-Only Query (Administrator):**
   - Check `collegeservices_db.users` for `ao_user`, `creator_user`, `mod_user`, `super_ao_user`, `ao_seminar_admin`, `creator_seminar_user` to confirm whether they are test-only fixtures or pre-existing accounts.
   - Check `collegeservices_db.email_deduplication_claims` for `TEST-ELEC-AO-01:*`, `ECE-ELEC-0003:*`, and `ECE-ELEC-0004:*` (or await TTL expiration).
   - Check any electrical-issue sequence/counter collection if `ECE-ELEC-0003` / `ECE-ELEC-0004` incremented a department sequence counter.
2. **Sender Mailbox (`collegeservice2026@gmail.com`):**
   - Inspect Sent folder / bounce notifications for `ao@nrtec.in` (`ECE-ELEC-0003`, `ECE-ELEC-0004`) and `@test.nec.edu` bounce-backs.
