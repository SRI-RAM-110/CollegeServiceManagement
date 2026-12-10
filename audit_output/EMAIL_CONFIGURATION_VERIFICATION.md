# Email Configuration & Phase 2 Security Verification (Read-Only)

**Date:** 2026-12-05  

---

## 1. Configuration Verification (`application.properties`, `application-local.properties`, `EmailService.java`, `apps-script/Code.gs`)

| Item | Configuration / Implementation | Status |
|---|---|---|
| **SMTP Provider (`local`)** | `smtp.gmail.com:587`, `auth=true`, `starttls.enable=true`, `starttls.required=true`, `TLSv1.2 TLSv1.3`, 15s timeouts | Configured (8 `SMTP_ACCEPTED`, 12 `FAILED` quota errors in history) |
| **Apps Script Provider (`apps-script`)** | `APP_SCRIPT_MAIL_URL` + `APP_SCRIPT_MAIL_SECRET`, 20s/30s HTTP timeouts, `Code.gs` shared secret + PDF validation | Configured on Render (117 `SMTP_ACCEPTED`, 83 `SENT` in history) |
| **Sender Identity & Name** | `collegeservice2026@gmail.com` (`local.mail.username`), display name `NEC Service Management` | Configured |
| **Feature Flags (Phase 2)** | `app.mail.test-attachment.enabled=false`, `app.mail.test-email.enabled=false`, `app.mail.test-email.allowed-recipients=""`, `app.announcements.email-broadcast.enabled=false` | Verified safe defaults |
| **Deduplication** | `EmailDeduplicationService` (`email_deduplication_claims`), `activeDeduplicationKeys`, `email_logs` check | Verified (70 `COMPLETED` claims) |
| **Async & Error Handling** | `@EnableAsync` on `CollegeServicesApplication`, `@Async` on `sendNotificationEmailAsync` & `sendPasswordResetEmailAsync`, `try/catch` isolation | Verified (no transaction rollback on email failure) |
| **Retry Behavior** | None (single attempt per dispatch) | Verified |

---

## 2. Phase 2 Security Fixes Verification (Task 7)

- **SEC-01 (`NotificationController.sendTestEmail`):** Verified feature flag, allowlist, format validation, and 60s cooldown rate limiting in place.
- **SEC-02 (`AnnouncementController.createAnnouncement` & `NotificationService`):** Verified `sendEmail=false` default, `AO_ADMIN`/`CREATOR` gate when enabled, browser/push/FCM preserved, and `isSyntheticTestAccount` filtering on `ALL` broadcasts. *Remaining limitation:* Role-targeted broadcasts still include active synthetic accounts in Atlas.
- **SEC-03 (`EmailService.buildHtmlEmailBody` & `buildPasswordResetHtml`):** Verified `HtmlUtils.htmlEscape(...)` applied to all dynamic fields.
- **SEC-04 (`EmailService.isOperationalWorkflow`):** Verified `ELE`, `STA`, `MEAL` prefixes aligned with `resolvePortalPath`.
- **SEC-05 (`EmailService.dispatchAttachmentViaSmtp`):** Verified `sanitizeErrorMessage` and `sanitizeForLog` applied.
