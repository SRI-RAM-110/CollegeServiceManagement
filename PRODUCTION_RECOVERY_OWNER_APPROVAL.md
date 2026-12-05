# Production Recovery Owner Approval Record

**Project:** NEC College Department Services Management System  
**Incident Reference:** Unsafe Maven integration test runs (`task-141` & `task-168`) against `collegeservices_db`  
**Status:** **OUT OF SCOPE / FROZEN BY OWNER INSTRUCTION** — *The project owner has instructed that all existing users, accounts, roles, and permissions remain frozen and unchanged. No restoration, deletion, inspection, or modification of user documents has been or will be performed.*

---

## 1. Six Affected User Documents (`collegeservices_db.users`) — **OUT OF SCOPE / UNRESOLVED**

Affected `userId`s upserted by `ResourceManagementIntegrationVerificationTest.saveOrUpdateUser(...)`:
`ao_user`, `creator_user`, `mod_user`, `super_ao_user`, `ao_seminar_admin`, `creator_seminar_user`.

- **Status:** **OUT OF SCOPE / UNRESOLVED** (per owner freeze on all user accounts and roles).
- **Confirmed Fact:** Neither recovered nor verified against production Atlas; no user document inspection, deletion, or restoration was performed.

- **Current Evidence:** `saveOrUpdateUser` executed `userRepository.findByUserId(userId).orElse(new User())` and saved `userId`, `email` (`<userId>@nrtec.edu`), `role`, `roles`, and `active = true` without `@AfterEach` cleanup. Codebase search confirms none of these 6 `userId`s appear in `src/main/java` seeders.
- **Historical Evidence Availability:** **UNAVAILABLE** locally (no Atlas snapshot, backup, or pre-run audit log in workspace).
- **Known vs. Unknown:**
  - *Known:* Fields overwritten by the test (`email`, `role`, `roles`, `active=true`).
  - *Unknown:* Whether any of the 6 `userId`s pre-existed in Atlas prior to `2026-12-05T16:07` IST, their original `password`/`name`/`department`/`role` values, and whether any workflow depends on them.

### Recovery Options & Consequences
- **Option 1 — Read-Only Atlas Inspection First (Recommended):** Atlas admin inspects `createdAt`, `name`, and `password` on these 6 documents.
  - *Consequence:* Zero risk of data loss; establishes whether documents are test-only inserts or overwritten accounts.
- **Option 2 — Delete Confirmed Test-Only Documents:** If Option 1 proves all 6 were newly created at `~16:07–16:11` IST with no password/real profile, delete by exact `_id`.
  - *Consequence:* Removes stale synthetic accounts; **unsafe if executed without Option 1**, as deleting a pre-existing account would break user access.
- **Option 3 — Restore from Atlas Snapshot / Point-in-Time Backup:** If Option 1 shows any document pre-existed, restore that document from pre-`16:06` IST Atlas backup.
  - *Consequence:* Restores exact prior state; requires Atlas backup availability.

---

## 2. Two AO Notification Deduplication Claims (`collegeservices_db.email_deduplication_claims`)

- **Affected Document `_id`s:**
  1. `ECE-ELEC-0003:GENERAL_NOTIFICATION:ao@nrtec.in` (`task-141`, created `16:08:22.500`, completed `16:08:29.630`, 30-day TTL expiring `2027-01-04`)
  2. `ECE-ELEC-0004:GENERAL_NOTIFICATION:ao@nrtec.in` (`task-168`, created `16:11:14.795`, completed `16:11:22.674`, 30-day TTL expiring `2027-01-04`)
- **Known vs. Unknown:**
  - *Known:* Both claims are `COMPLETED` and active in `email_deduplication_claims`; their corresponding `electrical_issue_requests` (`ECE-ELEC-0003`, `ECE-ELEC-0004`) were deleted in `@AfterEach`.
  - *Unknown:* Whether the ECE electrical request sequence counter can reuse `ECE-ELEC-0003` or `ECE-ELEC-0004` within 30 days.

### Recovery Options & Consequences
- **Option 1 — Delete Exact 2 `_id`s (or all 8 test claim `_id`s) via Atlas Admin:**
  - *Consequence:* Eliminates any chance of suppressing an email to `ao@nrtec.in` if `ECE-ELEC-0003`/`0004` were ever reused; zero impact on other production deduplication leases if deleted strictly by exact `_id`.
- **Option 2 — Leave to 30-Day TTL Expiration (`2027-01-04`):**
  - *Consequence:* Zero manual DB action, but if `ECE-ELEC-0003` or `ECE-ELEC-0004` is reassigned to a real request before `2027-01-04`, `EmailDeduplicationService` will suppress the `GENERAL_NOTIFICATION` email to `ao@nrtec.in`.

---

## Owner Sign-Off
- [ ] Approve Read-Only Atlas Inspection + Selected Recovery Option for 6 `users` docs
- [ ] Approve Selected Option for 2 `ao@nrtec.in` `email_deduplication_claims` docs
