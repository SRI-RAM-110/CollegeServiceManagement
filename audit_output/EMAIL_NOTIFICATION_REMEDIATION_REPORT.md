# Email Notification Remediation Report (Phase 2)

**Project:** NEC College Department Services Management System  
**Repository:** `CollegeServiceManagement`  
**Phase:** Phase 2 — Security Remediation & Isolated Verification  
**Date:** 2026-12-05  

---

## 1. Git Checkpoint Details

- **Branch:** `main`
- **Base Commit:** `4132e44` (`almost completed`)
- **Checkpoint Tag:** `pre-email-security-remediation-20261205` (created prior to any code edits)

---

## 2. Defects Fixed

| ID | Severity | Summary | Status |
|---|---|---|---|
| **SEC-01** | High | Secured `POST /api/notifications/test-email` with feature flag, allowlist, format validation, and cooldown rate limiting | **Fixed** |
| **SEC-02** | High | Prevented automatic bulk email blasts on announcement creation (`POST /api/announcements`); preserved browser, Web Push, and FCM notifications; excluded synthetic test accounts on `ALL` broadcasts | **Fixed** |
| **SEC-03** | Medium | Added HTML-entity escaping (`HtmlUtils.htmlEscape`) to all dynamic fields in `buildHtmlEmailBody` and `buildPasswordResetHtml` | **Fixed** |
| **SEC-04** | Medium | Aligned `EmailService.isOperationalWorkflow` reference ID prefixes (`ELE`, `STA`, `MEAL`) with `resolvePortalPath` | **Fixed** |
| **SEC-05** | Low | Sanitized exception messages and recipients in `EmailService.dispatchAttachmentViaSmtp` | **Fixed** |

---

## 3. Files Modified & Added

### Modified Application Files
1. `backend/src/main/resources/application.properties`
2. `backend/src/main/java/com/nec/collegeservices/controller/NotificationController.java`
3. `backend/src/main/java/com/nec/collegeservices/service/NotificationService.java`
4. `backend/src/main/java/com/nec/collegeservices/controller/AnnouncementController.java`
5. `backend/src/main/java/com/nec/collegeservices/service/EmailService.java`

### Modified / Added Test Files
6. `backend/src/test/java/com/nec/collegeservices/service/Phase4SecurityRemediationTest.java` (updated `testSendTestEmail_AuthorizedAndUnauthorized` for feature-flag & allowlist behavior)
7. `backend/src/test/java/com/nec/collegeservices/service/EmailSecurityRemediationTest.java` (new unit & security test suite)

---

## 4. Root Cause & Implementation Details

### SEC-01: `NotificationController.sendTestEmail`
- **Root Cause:** Endpoint enforced `@PreAuthorize("hasRole('AO_ADMIN')")` but accepted any arbitrary `targetEmail` parameter with no feature flag, allowlist, or rate limit.
- **Fix:** Added `app.mail.test-email.enabled` (default `false`), `app.mail.test-email.allowed-recipients` (default empty `""`), and `app.mail.test-email.cooldown-seconds` (default `60`). Enforced `EmailRecipientValidator` normalization/validation, allowlist membership check (`403 Forbidden` if disabled or unapproved), and per-caller/recipient cooldown (`429 Too Many Requests`).

### SEC-02: `AnnouncementController.createAnnouncement` & `NotificationService`
- **Root Cause:** `AnnouncementController` called `notificationService.sendNotification("ALL", targetDept, null, ...)`, which unconditionally invoked `emailService.sendNotificationEmailAsync(saved)` and emailed all active users in Atlas.
- **Fix:** Added an overloaded `NotificationService.sendNotification(..., boolean sendEmail)` method (preserving the 8-arg signature defaulting to `true`). `AnnouncementController` now defaults `sendEmail` to `false` via `app.announcements.email-broadcast.enabled=false`, and when enabled requires `AO_ADMIN` or `CREATOR`. Browser `Notification` persistence, Web Push (`PushService`), and mobile FCM (`FcmService`) remain untouched. Added `EmailService.isSyntheticTestAccount(User)` to exclude synthetic/test accounts (`@nrtec.edu`, `@nec.edu.in`, `@test.nec.edu`, `@nrtec.local`, `dept_user_blocked`, `sriramsriram123654`) from `ALL` broadcasts.

### SEC-03: HTML Escaping in `EmailService`
- **Root Cause:** `buildHtmlEmailBody` and `buildPasswordResetHtml` interpolated `title`, `message`, `serviceName`, `reqId`, `portalUrl`, `userName`, and `resetLink` directly into HTML.
- **Fix:** Escaped all dynamic values with `org.springframework.web.util.HtmlUtils.htmlEscape(...)` while preserving the existing HTML layout and styling.

### SEC-04: Reference ID Prefix Mismatch in `EmailService.isOperationalWorkflow`
- **Root Cause:** `isOperationalWorkflow` checked `ELC-`, `STN-`, `MLS-`, whereas `resolvePortalPath` and request ID generators use `ELE`, `STA`, `MEAL`.
- **Fix:** Updated `isOperationalWorkflow` to recognize `ELE`, `STA`, `MEAL` (both prefix and `-ELE-`/`-STA-`/`-MEAL-`) alongside legacy `ELC-`, `STN-`, `MLS-`.

### SEC-05: Exception Sanitization in `EmailService.dispatchAttachmentViaSmtp`
- **Root Cause:** `dispatchAttachmentViaSmtp` logged and saved raw `e.getMessage()` on SMTP failure.
- **Fix:** Wrapped error message with `sanitizeErrorMessage(e.getMessage(), mailPassword, appsScriptSecret)` for `EmailLog.errorMessage` and `sanitizeForLog(...)` for log output.

---

## 5. Tests Added & Executed

### New Test Suite: `EmailSecurityRemediationTest.java` (8 tests)
- `testTestEmailEndpointSecurityControls` (feature flag, allowlist, format validation, cooldown rate limit)
- `testAnnouncementBroadcastDisabledByDefaultAndPreservesBrowserPush`
- `testAnnouncementBroadcastAuthorizationAndSyntheticExclusion`
- `testHtmlEscapingInTemplates`
- `testOperationalPrefixConsistency` (`ELE`, `STA`, `MEAL`, `ELC-`, `STN-`, `MLS-`, `SEM-`, `ACC-`, `TRN-`)
- `testDispatchAttachmentExceptionSanitization`
- `testDuplicateEmailPrevention`
- `testRoleBasedRecipientResolution`

### Verification Commands & Results
1. **Backend Isolated Unit & Security Suite:**
   `mvn test -Dtest="EmailSecurityRemediationTest,Phase4SecurityRemediationTest,AdminEmailTestControllerTest,EmailServiceTest,EmailRecipientValidatorTest,EmailDeduplicationServiceTest,AoAdminNotificationIsolationTest,ModuleNotificationRoutingTest,GlobalEmailRecipientResolutionTest"`
   - **Result:** **Tests run: 146, Failures: 0, Errors: 0, Skipped: 0** (`BUILD SUCCESS`)
2. **Frontend Production Build (`npm run build`):**
   - **Result:** **Passed** (`vite build`, 2014 modules transformed, built in 2.00s)
3. **Frontend Lint (`npm run lint`):**
   - **Result:** **Passed** (`0 errors`, 271 pre-existing warnings)

---

## 6. Recipient Resolution Analysis (Task 6 — Requires Administrative Approval)

No MongoDB Atlas records were modified. The following Atlas data issues require administrative review before/during Phase 3:

1. **AO Account (`ao` / `ao@nrtec.in`) Missing `AO_ADMIN` Role:**
   - Currently `ao` has `role="DEPARTMENT_USER"` and `servicePermissions=["TRANSPORT_ADMIN", "STATIONERY_ADMIN", "MEALS_ADMIN"]`.
   - Any notification targeting `recipientRole="AO_ADMIN"` with `recipientUserId=null` resolves to **0 recipients** because `EmailService` L497–501 filters `AO_ADMIN` operational workflows to `userId="ao"`, but `ao` is excluded earlier by `u.hasRole("AO_ADMIN")`.
   - **Action for Approval:** Grant `AO_ADMIN` in `ao.roles` (or `ao.servicePermissions`) in Atlas, OR route via `recipientUserId="ao"`.
2. **Synthetic Test Accounts Active in Atlas:**
   - `mod_user@nrtec.edu` (`TRANSPORT_ADMIN`), `electrician_user@nec.edu.in` (`ELECTRICIAN`), `gen_operator@nec.edu.in` (`GENERATOR_OPERATOR`), and `ao_user`/`super_ao_user`/`ao_seminar_admin` (`@nrtec.edu`) are active in Atlas.
   - `ALL` broadcasts now exclude them in code, but role-targeted broadcasts (`TRANSPORT_ADMIN`, `ELECTRICIAN`, `GENERATOR_OPERATOR`) still include them because they hold those roles in Atlas.
   - **Action for Approval:** Deactivate (`active: false`) or remove synthetic test accounts in Atlas if they should not receive operational role emails.
3. **Missing `CANTEEN_INCHARGE` and `DRIVER` Accounts:**
   - Zero users in Atlas hold `CANTEEN_INCHARGE` or `DRIVER`, and all 5 `vehicles` have `driverUserId: null`. Both workflows safely fall back to `ao@nrtec.in`.
4. **`DEPARTMENT_HOD` for `ADMIN` Department:**
   - Bookings created by `ADMIN`-department users (e.g., `ao`) log `SKIPPED_NO_RECIPIENTS` for `DEPARTMENT_HOD` because no HOD exists for `ADMIN`. This is expected behavior.
5. **Seminar Coordinator Assignment:**
   - Works via `User.assignedHallIds` fallback in `SeminarService.getCoordinatorUserIdsForHall`, covering `SH-1`–`SH-5` and `TH-1`.

---

## 7. `AUTH-02` Assessment & Recommendation (Task 7 — Not Implemented)

User lifecycle operations in `AdminUserService` currently have no email notifications. Recommended design for future approval:

| Event | Recommended Recipient(s) | Include User Confirmation? | Include Admin Alert? | Must NEVER Appear in Email |
|---|---|---|---|---|
| **User Account Created** | New user's email | Yes (welcome + login URL + `mustChangePassword` notice) | Optional (`AO_ADMIN` audit log) | **Never include plaintext/temporary passwords** if avoidable; prefer a one-time password-setup link or out-of-band credential handoff. |
| **Account Activated / Deactivated** | Affected user's email | Yes (status change notice) | Optional (`AO_ADMIN` / `CREATOR`) | Internal reason codes, JWTs, or other users' data. |
| **Role / Permission Changed** | Affected user's email | Yes (updated role/service summary) | Yes (`AO_ADMIN` / `CREATOR`) | Internal permission flags/secrets. |
| **Admin-Triggered Password Reset** | Affected user's email | Yes (use one-time reset link, 15-min expiry) | Optional | **Never include raw reset tokens in logs** or plaintext passwords in email body. |

---

## 8. Remaining Risks & Recommended Next Steps

- **Remaining Risks:** Live SMTP/Apps Script inbox delivery has not yet been executed in Phase 2 (by design); `mod_user@nrtec.edu` and other synthetic Atlas accounts remain active until administrative cleanup.
- **Next Steps (Phase 3):** Upon your approval, execute controlled live email delivery tests to `sriramsriram123654@gmail.com` (and CC `zsonsoul@gmail.com` where applicable) and produce `EMAIL_NOTIFICATION_DELIVERY_TEST_REPORT.md` and `EMAIL_NOTIFICATION_FINAL_VERIFICATION_REPORT.md`.
