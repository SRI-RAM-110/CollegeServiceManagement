# Production Test Data Recovery Plan

**Project:** NEC College Department Services Management System  
**Scope:** Strictly read-only recovery assessment for production MongoDB Atlas (`collegeservices_db`) modifications and SMTP events caused by unsafe Maven integration test runs (`task-141` and `task-168`). No database writes, deletes, restores, or tests were performed.

---

## 1. Evidence Sources

- **Maven Execution Logs:** `task-141.log` (`2026-12-05T16:06:39`–`16:09:14` IST), `task-168.log` (`2026-12-05T16:09:51`–`16:12:00` IST)
- **Surefire Reports:** `backend/target/surefire-reports/`
- **Source Code Inspected (Read-Only):**
  - `backend/src/test/java/com/nec/collegeservices/ResourceManagementIntegrationVerificationTest.java`
  - `backend/src/test/java/com/nec/collegeservices/ElectricalIssueLifecycleEndToEndAuditTest.java`
  - `backend/src/main/java/com/nec/collegeservices/model/EmailDeduplicationClaim.java`
  - `backend/src/main/java/com/nec/collegeservices/service/EmailDeduplicationService.java`
- **Prior Audit Reports (Preserved Unmodified):** `BACKEND_TEST_EXECUTION_SAFETY_AUDIT.md`, `PRODUCTION_TEST_EXECUTION_IMPACT_REPORT.md`

---

## 2. Six Affected User Documents (`collegeservices_db.users`)

Affected `userId`s targeted by `ResourceManagementIntegrationVerificationTest.saveOrUpdateUser(...)`:
- `ao_user`
- `creator_user`
- `mod_user`
- `super_ao_user`
- `ao_seminar_admin`
- `creator_seminar_user`

### Assessment (Facts vs. Assumptions)
- **Confirmed Facts:**
  - Codebase search across `backend/src` shows these 6 `userId`s appear **only** in `ResourceManagementIntegrationVerificationTest.java` (never in `src/main/java` seeders/initializers).
  - `saveOrUpdateUser` executed `userRepository.findByUserId(userId).orElse(new User())` and saved `userId`, `email` (`<userId>@nrtec.edu`), `role`, `roles`, and `active = true`. It did not touch `password`, `name`, or `department` if a record existed.
- **Unresolved (Requires Atlas Admin Read-Only Check):**
  - Because no Atlas backup, snapshot, or pre-run audit log is available locally, it is **UNRESOLVED** whether each document was newly inserted or updated over a pre-existing record, and original values (if any) cannot be recovered from local logs.
  - **Workflow Dependency:** Unlikely for real users given the synthetic naming, but **UNRESOLVED** until an Atlas admin checks `createdAt`, `password` presence, and `name` on those 6 documents.

---

## 3. Eight Email-Deduplication Claims (`collegeservices_db.email_deduplication_claims`)

Per `EmailDeduplicationClaim.java`, the MongoDB `_id` is the deterministic key `referenceId:eventCategory:email`, and `retentionExpiresAt` is set to `now + 30 days` upon `COMPLETED` status (`2027-01-04` IST). All 8 claims are **currently active** (not yet TTL-expired):

| # | Exact Document `_id` | Associated Test Request | Created (IST) | Completed (IST) | Interference Risk |
|---|---|---|---|---|---|
| 1 | `TEST-ELEC-AO-01:GENERAL_NOTIFICATION:audit_elec_2@test.nec.edu` | `TEST-ELEC-AO-01` (`task-141`) | `16:08:08.227` | `16:08:16.547` | None (synthetic ID & domain) |
| 2 | `TEST-ELEC-AO-01:GENERAL_NOTIFICATION:audit_tech_1@test.nec.edu` | `TEST-ELEC-AO-01` (`task-141`) | `16:08:09.699` | `16:08:16.547` | None (synthetic ID & domain) |
| 3 | `TEST-ELEC-AO-01:REQUEST_CANCELLED:audit_tech_1@test.nec.edu` | `TEST-ELEC-AO-01` (`task-141`) | `16:08:11.447` | `16:08:17.565` | None (synthetic ID & domain) |
| 4 | `TEST-ELEC-AO-01:REQUEST_CANCELLED:audit_elec_2@test.nec.edu` | `TEST-ELEC-AO-01` (`task-141`) | `16:08:11.547` | `16:08:17.873` | None (synthetic ID & domain) |
| 5 | `ECE-ELEC-0003:GENERAL_NOTIFICATION:audit_tech_1@test.nec.edu` | `ECE-ELEC-0003` (`task-141`) | `16:08:22.295` | `16:08:29.830` | None (`@test.nec.edu`) |
| 6 | `ECE-ELEC-0003:GENERAL_NOTIFICATION:ao@nrtec.in` | `ECE-ELEC-0003` (`task-141`) | `16:08:22.500` | `16:08:29.630` | **Conditional:** blocks `ECE-ELEC-0003` notification to `ao@nrtec.in` if `ECE-ELEC-0003` is ever reused within 30 days |
| 7 | `ECE-ELEC-0004:GENERAL_NOTIFICATION:audit_tech_1@test.nec.edu` | `ECE-ELEC-0004` (`task-168`) | `16:11:14.609` | `16:11:22.801` | None (`@test.nec.edu`) |
| 8 | `ECE-ELEC-0004:GENERAL_NOTIFICATION:ao@nrtec.in` | `ECE-ELEC-0004` (`task-168`) | `16:11:14.795` | `16:11:22.674` | **Conditional:** blocks `ECE-ELEC-0004` notification to `ao@nrtec.in` if `ECE-ELEC-0004` is ever reused within 30 days |

- **Safe Restoration Procedure:** Claims #1–#5 and #7 can safely expire via the 30-day TTL or be deleted by `_id` by an Atlas admin. Claims #6 and #8 (`ECE-ELEC-0003:GENERAL_NOTIFICATION:ao@nrtec.in` and `ECE-ELEC-0004:GENERAL_NOTIFICATION:ao@nrtec.in`) should be deleted by exact `_id` by an Atlas admin if `ECE-ELEC-0003` or `ECE-ELEC-0004` could be reassigned to a new real request before `2027-01-04`.

---

## 4. Email Activity (Preserved 8 SMTP Acceptance Events)

| # | Run | Timestamp (IST) | Recipient | Subject | Request ID | SMTP MessageId | Delivery Status |
|---|---|---|---|---|---|---|---|
| 1 | `task-141` | `16:08:16.343` | `audit_elec_2@test.nec.edu` | `[NEC Services] Electrical Issue Assigned (EMERGENCY) (TEST-ELEC-AO-01)` | `TEST-ELEC-AO-01` | `<1863069200.13.1796467093764@localhost>` | SMTP Accepted (`UNRESOLVED` downstream) |
| 2 | `task-141` | `16:08:16.343` | `audit_tech_1@test.nec.edu` | `[NEC Services] Electrician Reassigned (TEST-ELEC-AO-01)` | `TEST-ELEC-AO-01` | `<2095444260.12.1796467093764@localhost>` | SMTP Accepted (`UNRESOLVED` downstream) |
| 3 | `task-141` | `16:08:17.381` | `audit_tech_1@test.nec.edu` | `[NEC Services] Electrical Issue Cancelled (TEST-ELEC-AO-01)` | `TEST-ELEC-AO-01` | `<1932475670.14.1796467095125@localhost>` | SMTP Accepted (`UNRESOLVED` downstream) |
| 4 | `task-141` | `16:08:17.766` | `audit_elec_2@test.nec.edu` | `[NEC Services] Electrical Issue Cancelled (TEST-ELEC-AO-01)` | `TEST-ELEC-AO-01` | `<2032993794.15.1796467095451@localhost>` | SMTP Accepted (`UNRESOLVED` downstream) |
| 5 | `task-141` | `16:08:29.529` | `ao@nrtec.in` | `[NEC Services] Unassigned Electrical Issue (HIGH) (ECE-ELEC-0003)` | `ECE-ELEC-0003` | `<1008602569.23.1796467107277@localhost>` | SMTP Accepted (`UNRESOLVED` downstream) |
| 6 | `task-141` | `16:08:29.747` | `audit_tech_1@test.nec.edu` | `[NEC Services] Electrical Issue Reported (ECE-ELEC-0003)` | `ECE-ELEC-0003` | `<1951487461.22.1796467107183@localhost>` | SMTP Accepted (`UNRESOLVED` downstream) |
| 7 | `task-168` | `16:11:22.571` | `ao@nrtec.in` | `[NEC Services] Unassigned Electrical Issue (HIGH) (ECE-ELEC-0004)` | `ECE-ELEC-0004` | `<924364331.6.1796467280048@localhost>` | SMTP Accepted (`UNRESOLVED` downstream) |
| 8 | `task-168` | `16:11:22.674` | `audit_tech_1@test.nec.edu` | `[NEC Services] Electrical Issue Reported (ECE-ELEC-0004)` | `ECE-ELEC-0004` | `<874471562.7.1796467280048@localhost>` | SMTP Accepted (`UNRESOLVED` downstream) |

---

## 5. Record-by-Record Recovery Matrix

| Record | Original state known? | Current state known? | Recovery possible? | Recommended action |
|---|---|---|---|---|
| `users`: `ao_user` | **UNRESOLVED** (not in app seeders; no pre-run snapshot) | Partially (test fields overwritten) | Only via Atlas snapshot if pre-existing | Admin: inspect `createdAt`/`password`/`name`; delete only if confirmed test-created, else restore from Atlas backup. |
| `users`: `creator_user` | **UNRESOLVED** | Partially | Only via Atlas snapshot if pre-existing | Same as above. |
| `users`: `mod_user` | **UNRESOLVED** | Partially | Only via Atlas snapshot if pre-existing | Same as above. |
| `users`: `super_ao_user` | **UNRESOLVED** | Partially | Only via Atlas snapshot if pre-existing | Same as above. |
| `users`: `ao_seminar_admin` | **UNRESOLVED** | Partially | Only via Atlas snapshot if pre-existing | Same as above. |
| `users`: `creator_seminar_user` | **UNRESOLVED** | Partially | Only via Atlas snapshot if pre-existing | Same as above. |
| `email_deduplication_claims`: `TEST-ELEC-AO-01:*` (4 docs) | Known absent before `task-141` | Known (`COMPLETED`, TTL `2027-01-04`) | Yes (delete by `_id` or TTL) | Allow 30-day TTL expiry or admin delete by exact `_id`. |
| `email_deduplication_claims`: `ECE-ELEC-0003:*` (2 docs) | Known absent before `task-141` | Known (`COMPLETED`, TTL `2027-01-04`) | Yes (delete by `_id`) | Admin: delete `ECE-ELEC-0003:GENERAL_NOTIFICATION:ao@nrtec.in` (and `@test.nec.edu` doc) by `_id` if `ECE-ELEC-0003` can be reused. |
| `email_deduplication_claims`: `ECE-ELEC-0004:*` (2 docs) | Known absent before `task-168` | Known (`COMPLETED`, TTL `2027-01-04`) | Yes (delete by `_id`) | Admin: delete `ECE-ELEC-0004:GENERAL_NOTIFICATION:ao@nrtec.in` (and `@test.nec.edu` doc) by `_id` if `ECE-ELEC-0004` can be reused. |

---

## 6. Risks & Administrator Assistance Required

- **Risks of Blind Deletion/Restoration:**
  - Deleting the 6 `users` documents without first inspecting `createdAt` and `password` risks removing a real account if one happened to share a `userId`.
  - Deleting `email_deduplication_claims` blindly by wildcard risks removing legitimate production deduplication leases; any manual cleanup must target **only** the 8 exact `_id`s listed in Section 3.
  - Sequence counter impact for `ECE-ELEC-0003` / `ECE-ELEC-0004` is **UNRESOLVED**; do not manually reset counters without verifying current production ECE electrical ticket IDs.
- **Administrator Assistance Required:**
  1. Read-only Atlas inspection of the 6 `users` documents (and Atlas Point-in-Time Restore / snapshot check if any pre-existed).
  2. Optional targeted deletion of the 8 exact `email_deduplication_claims` `_id`s (especially the two `ao@nrtec.in` claims).
  3. Notify `ao@nrtec.in` (if appropriate) that the two `[NEC Services] Unassigned Electrical Issue (HIGH)` emails for `ECE-ELEC-0003` and `ECE-ELEC-0004` were test-generated.
