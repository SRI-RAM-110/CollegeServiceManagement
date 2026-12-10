# Email Notification Security Audit

**Project:** NEC College Department Services Management System  
**Audit Phase:** Phase 1 — Read-Only Security Assessment (Updated after Phase 2 Remediation)  
**Date:** 2026-12-05  

---

## 1. Security Findings

| ID | Severity | Component / Endpoint | Finding | Risk / Impact | Remediation Status |
|---|---|---|---|---|---|
| SEC-01 | **High** | `NotificationController.sendTestEmail` (`POST /api/notifications/test-email`) | Protected by `@PreAuthorize("hasRole('AO_ADMIN')")`, which previously allowed any `AO_ADMIN` user to send a test email to any arbitrary `targetEmail` without an allowlist check or feature flag. | Compromised or unauthorized `AO_ADMIN` account could use the backend/SMTP relay to send emails to arbitrary external recipients. | **REMEDIATED (Phase 2):** Added `app.mail.test-email.enabled=false`, `app.mail.test-email.allowed-recipients`, `EmailRecipientValidator` check, and 60s cooldown rate limit. |
| SEC-02 | **High** | `AnnouncementController.createAnnouncement` (`POST /api/announcements`) | Previously called `notificationService.sendNotification("ALL", targetDept, null, ...)` which triggered `EmailService` to email every active user in Atlas. | Bulk email blast can exhaust Gmail's daily sending limit (`550-5.4.5`) and deliver to synthetic test accounts. | **REMEDIATED (Phase 2):** Added `sendEmail` flag in `NotificationService`, disabled announcement email broadcast by default (`app.announcements.email-broadcast.enabled=false`), required `AO_ADMIN`/`CREATOR` when enabled, and excluded synthetic accounts on `ALL` broadcasts. Browser/push/FCM preserved. |
| SEC-03 | **Medium** | `EmailService.buildHtmlEmailBody` & `buildPasswordResetHtml` | Dynamic fields were concatenated directly into HTML without HTML-entity escaping. | User-controlled fields containing HTML/markup could render unescaped in email body. | **REMEDIATED (Phase 2):** Escaped all dynamic values via `HtmlUtils.htmlEscape(...)`. |
| SEC-04 | **Medium** | `EmailService.isOperationalWorkflow` | Reference ID prefixes checked `ELC-`, `STN-`, `MLS-`, whereas `resolvePortalPath` checks `ELE`, `STA`, `MEAL`. | `ELE`/`STA`/`MEAL` IDs could be misclassified if `service` is omitted. | **REMEDIATED (Phase 2):** Added `ELE`, `STA`, `MEAL` prefix and infix checks. |
| SEC-05 | **Low** | `EmailService.dispatchAttachmentViaSmtp` | Stored raw `e.getMessage()` in `EmailLog.errorMessage` instead of calling `sanitizeErrorMessage(...)`. | Could store unredacted exception message in `email_logs`. | **REMEDIATED (Phase 2):** Sanitized with `sanitizeErrorMessage` and `sanitizeForLog`. |

---

## 2. Positive Security Controls Verified

- `SecurityConfig` restricts `/api/admin/email/**` and `/api/notifications/test-email` to `hasRole("AO_ADMIN")`.
- `AdminEmailTestController` (`/api/admin/email/test-attachment`) enforces feature flag `app.mail.test-attachment.enabled=false`, recipient allowlist `collegeservice2026@gmail.com`, in-memory `AtomicBoolean` guard, and MongoDB `email_logs` + `email_deduplication_claims` deduplication.
- `EmailRecipientValidator` rejects quote characters, malformed institutional domains (`nrtec.i`, `nrtec.co`, `nrtec.com`), and truncated consumer domains (`gmail.co`, `outlook.co`, `yahoo.co`).
- `EmailService.sanitizeErrorMessage` and `sanitizeForLog` redact passwords, Apps Script secrets, and Bearer tokens and strip CRLF characters.
- `apps-script/Code.gs` authenticates via `RELAY_SECRET` in Script Properties, validates email format, enforces PDF-only attachments (`%PDF-` magic header, max 10 MB/file, 20 MB total), and never logs secrets.
