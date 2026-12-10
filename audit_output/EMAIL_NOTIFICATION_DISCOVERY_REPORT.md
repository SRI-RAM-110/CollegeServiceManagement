# Email Notification Discovery Report

**Project:** NEC College Department Services Management System  
**Repository:** `CollegeServiceManagement`  
**Audit Phase:** Phase 1 — Read-Only Discovery  
**Date:** 2026-12-05  

---

## 1. Executive Summary

- **Total Backend Notification/Email Triggers Discovered:** 85 `notificationService.sendNotification(...)` calls + 3 direct `emailService.*` calls (`sendPasswordResetEmailAsync`, `sendEmailWithAttachment`, `sendTestEmail`) + 1 controlled attachment test endpoint (`AdminEmailTestController`).
- **Dual Delivery Architecture:**
  - **Standard Workflow Emails:** `NotificationService.sendNotification(...)` persists a `Notification` document in MongoDB, dispatches Web Push (`PushService`) and Mobile FCM (`FcmService`), and asynchronously invokes `EmailService.sendNotificationEmailAsync(saved)` (`@Async`).
  - **Direct Email Triggers:**
    1. `AuthService.forgotPassword` -> `EmailService.sendPasswordResetEmailAsync(...)`
    2. `SeminarInspectionService.distributeInspectionReport` -> `EmailService.sendEmailWithAttachment(...)` (generates PDF via `PdfGenerationService.generateInspectionReportPdf` and attaches it; skips generic `NotificationService` HTML email via title prefix `"Seminar Event Inspection Report"`).
    3. `NotificationController.sendTestEmail` -> `EmailService.sendTestEmail(...)`
    4. `AdminEmailTestController.dispatchTestAttachment` -> `EmailService.sendEmailWithAttachment(...)`
- **Scheduling (`@Scheduled`):** None. `@EnableAsync` is enabled on `CollegeServicesApplication`, `@EnableScheduling` is not used.

---

## 2. Mail & Provider Configuration

| Setting | Value / Source | Notes |
|---|---|---|
| Active Provider (Local) | `app.mail.provider=local` (`EmailService.getActiveProvider()`) | Uses `JavaMailSenderImpl` (SMTP). |
| Active Provider (Render Prod) | `apps-script` via `APP_MAIL_PROVIDER` | Uses `apps-script/Code.gs` HTTPS relay (`MailApp.sendEmail`). |
| SMTP Host / Port | `smtp.gmail.com:587` | `auth=true`, `starttls.enable=true`, `starttls.required=true`, `TLSv1.2 TLSv1.3` |
| SMTP Timeouts | `connectiontimeout=15000`, `timeout=15000`, `writetimeout=15000` | 15s timeouts; Apps Script HTTP client uses 20s (standard) / 30s (attachment). |
| Sender Address | `local.mail.username=collegeservice2026@gmail.com` (fallback `no-reply@nrtec.in`) | Display name: `NEC Service Management` (`app.mail.from-name`). |
| HTML & Attachment Support | `MimeMessageHelper(message, true, "UTF-8")` | Multipart HTML + plain-text; PDF attachments validated (`%PDF-` magic bytes, `.pdf` extension, max 10 MB). |
| Retry Mechanism | **None** | Single attempt per dispatch; failures logged to `email_logs` (`STATUS_FAILED`). |
| Duplicate-Send Prevention | `EmailDeduplicationService` + `activeDeduplicationKeys` + `email_logs` | Key format: `<referenceId>:<eventCategory>:<normalizedEmail>`. |
| Transaction Isolation | Non-blocking | `NotificationService` wraps `emailService.sendNotificationEmailAsync` in `try/catch`; email failures do not roll back bookings/requests. |

---

## 3. Complete Notification Inventory by Module

### A. Seminar Hall Management (`SeminarService`, `SeminarInspectionService`, `UnifiedRequestService`)

| ID | Trigger | Recipient Role | TO / CC | Subject / Template | Attachment | Browser Notif | Backend Method | API Endpoint | Status |
|---|---|---|---|---|---|---|---|---|---|
| SEM-01 | Booking submitted (Requester) | `DEPARTMENT_USER` | Requester (`userId`) / None | `[NEC Services] Seminar Request Submitted (<id>)` (HTML+Text) | None | Yes | `SeminarService.createBooking` (L1002) | `POST /api/seminar/book` | NOT_TESTED |
| SEM-02 | Booking submitted (AO) | `AO_ADMIN` | `"ao"` / None (`REQUEST_SUBMITTED` not in `isDepartmentEvent`) | `[NEC Services] New Seminar Hall Request (<id>)` | None | Yes | `SeminarService.createBooking` (L1020) | `POST /api/seminar/book` | NOT_TESTED |
| SEM-03 | Booking submitted (Hall Coordinator) | `SEMINAR_COORDINATOR` | `getCoordinatorUserIdsForHall(hall)` / None | `[NEC Services] New Seminar Hall Request (<id>)` | None | Yes | `SeminarService.createBooking` (L1033) | `POST /api/seminar/book` | NOT_TESTED |
| SEM-04 | Booking approved (Requester) | `DEPARTMENT_USER` | Requester / Hall CC + Dept HOD CC | `[NEC Services] Seminar Request Approved (<id>)` | None | Yes | `SeminarService.approveBooking` (L1380) | `POST /api/seminar/requests/{id}/approve` | NOT_TESTED |
| SEM-05 | Booking approved (HOD) | `DEPARTMENT_HOD` | Dept HOD / Hall CC + Dept HOD CC (deduped) | `[NEC Services] Seminar Request Approved (<id>) (<id>)` | None | Yes | `SeminarService.approveBooking` (L1392) | `POST /api/seminar/requests/{id}/approve` | NOT_TESTED |
| SEM-06 | Booking approved (Coordinator) | `SEMINAR_COORDINATOR` | Hall Coordinator / Hall CC + Dept HOD CC | `[NEC Services] Seminar Booking Confirmed (<id>)` | None | Yes | `SeminarService.approveBooking` (L1407) | `POST /api/seminar/requests/{id}/approve` | NOT_TESTED |
| SEM-07 | Booking approved (Tech/Gen/Elec) | `SEMINAR_TECHNICIAN`, `GENERATOR_OPERATOR`, `ELECTRICIAN` | Assigned tech / all active operators & electricians / **No CC** | `[NEC Services] ... Schedule Updated (<id>)` | None | Yes | `SeminarService` (L2423, L2576, L2705) | `POST /api/seminar/requests/{id}/approve` | NOT_TESTED |
| SEM-08 | Booking rejected | `DEPARTMENT_USER`, `SEMINAR_COORDINATOR` | Requester, Coordinator / Hall CC + Dept HOD CC | `[NEC Services] Seminar Request Rejected (<id>)` | None | Yes | `SeminarService.rejectBooking` (L1496, L1511) | `POST /api/seminar/requests/{id}/reject` | NOT_TESTED |
| SEM-09 | Cancellation requested | `AO_ADMIN` | `"ao"` / Hall CC + Dept HOD CC | `[NEC Services] Seminar Cancellation Requested (<id>)` | None | Yes | `SeminarService.requestCancellation` (L1609) | `POST /api/seminar/requests/{id}/cancel` | NOT_TESTED |
| SEM-10 | Cancellation approved | `DEPARTMENT_USER`, `SEMINAR_COORDINATOR`, Tech/Gen/Elec | Requester, Coordinator, Tech, Gen, Elec / Hall CC + Dept HOD CC (except tech/gen/elec) | `[NEC Services] Cancellation Approved (<id>)` | None | Yes | `SeminarService.approveCancellation` (L1685, L1700, L2535, L2663, L2792) | `POST /api/seminar/requests/{id}/cancel/approve` | NOT_TESTED |
| SEM-11 | Cancellation declined | `DEPARTMENT_USER` | Requester / Hall CC + Dept HOD CC | `[NEC Services] Cancellation Declined (<id>)` | None | Yes | `SeminarService.rejectCancellation` (L1776) | `POST /api/seminar/requests/{id}/cancel/reject` | NOT_TESTED |
| SEM-12 | Reschedule requested | `AO_ADMIN` | `"ao"` / Hall CC + Dept HOD CC | `[NEC Services] Seminar Reschedule Requested (<id>)` | None | Yes | `SeminarService.requestReschedule` (L1878) | `POST /api/seminar/requests/{id}/reschedule` | NOT_TESTED |
| SEM-13 | Reschedule approved | `DEPARTMENT_USER`, `SEMINAR_COORDINATOR` (new & old hall), Tech/Gen/Elec | Requester, Coordinators, Tech, Gen, Elec | `[NEC Services] Seminar Reschedule Approved (<id>)` | None | Yes | `SeminarService.approveReschedule` (L1993, L2006, L2021, L2467, L2494, L2622, L2751) | `POST /api/seminar/requests/{id}/reschedule/approve` | NOT_TESTED |
| SEM-14 | Reschedule declined | `DEPARTMENT_USER` | Requester / Hall CC + Dept HOD CC | `[NEC Services] Reschedule Declined (<id>)` | None | Yes | `SeminarService.rejectReschedule` (L2086) | `POST /api/seminar/requests/{id}/reschedule/reject` | NOT_TESTED |
| SEM-15 | AO direct cancellation | `DEPARTMENT_USER` | Requester / Hall CC + Dept HOD CC | `[NEC Services] Seminar Hall Booking Cancelled by AO Admin (<id>)` | None | Yes | `UnifiedRequestService` (L416) | `POST /api/requests/SEMINAR/{id}/cancel` | NOT_TESTED |
| SEM-16 | Inspection completed & PDF report | `SEMINAR_COORDINATOR`, `SEMINAR_TECHNICIAN`, `DEPARTMENT_USER` | Coordinator, Technician, Requester / **No CC** | `[NEC Inspection] Event Inspection Report — <hall> (<bookingId>)` | `NEC_Inspection_Report_<bookingId>_<date>.pdf` | Yes (generic email suppressed) | `SeminarInspectionService.distributeInspectionReport` (L563-630) | `POST /api/seminar/inspections/{id}/submit` & `/retry-distribution` | NOT_TESTED |

*Note on Pre-event / Post-event inspection:* Only completion of both phases (or final inspection completion) triggers `distributeInspectionReport` with the PDF attachment. Individual pre-event save without completion does not send an email.

---

### B & F. Accommodation & Hostel Management (`AccommodationService`, `UnifiedRequestService`)

| ID | Trigger | Recipient Role | TO / CC | Subject / Template | Attachment | Browser Notif | Backend Method | API Endpoint | Status |
|---|---|---|---|---|---|---|---|---|---|
| ACC-01 | Dual/Recurring/Single request submitted | `AO_ADMIN`, `DEPARTMENT_USER` | `"ao"`, Requester / None | `[NEC Services] New [Dual] Accommodation Request (<id>)` | None | Yes | `AccommodationService` (L434, L437, L682, L685, L756, L759) | `POST /api/accommodation/book` | NOT_TESTED |
| ACC-02 | AO forwards to Hostel Admin | `BOYS_HOSTEL_ADMIN` / `GIRLS_HOSTEL_ADMIN` / `AO_ADMIN` | Role-resolved (`hodeee` for Boys, `moturi` for Girls, `"ao"` for Guest House) / None | `[NEC Services] New Accommodation Request Forwarded (<id>)` | None | Yes | `AccommodationService.aoForwardRequest` (L1066) | `POST /api/accommodation/requests/{id}/forward` | NOT_TESTED |
| ACC-03 | AO direct approval | `DEPARTMENT_USER`, `AO_ADMIN`, Warden (`BOYS_HOSTEL_ADMIN` / `GIRLS_HOSTEL_ADMIN`) | Requester, `"ao"`, Warden / Dept HOD CC | `[NEC Services] Accommodation Request Approved (<id>)` | None | Yes | `AccommodationService` (L968, L981, L993) | `POST /api/accommodation/requests/{id}/approve` | NOT_TESTED |
| ACC-04 | AO rejection | `DEPARTMENT_USER` | Requester / Dept HOD CC | `[NEC Services] Accommodation Request Rejected by AO (<id>)` | None | Yes | `AccommodationService` (L1128) | `POST /api/accommodation/requests/{id}/reject` | NOT_TESTED |
| ACC-05 | Warden approval | `DEPARTMENT_USER`, `AO_ADMIN` | Requester, `"ao"` / Dept HOD CC | `[NEC Services] Accommodation Request Approved (<id>)` | None | Yes | `AccommodationService` (L1241, L1253) | `POST /api/accommodation/requests/{id}/approve` | NOT_TESTED |
| ACC-06 | Warden rejection | `DEPARTMENT_USER` | Requester / Dept HOD CC | `[NEC Services] Accommodation Request Rejected (<id>)` | None | Yes | `AccommodationService` (L1333) | `POST /api/accommodation/requests/{id}/reject` | NOT_TESTED |
| ACC-07 | Cancellation requested / approved / declined | `AO_ADMIN`, `DEPARTMENT_USER`, Warden | `"ao"`, Requester, Warden / Dept HOD CC | `[NEC Services] Accommodation Cancellation ... (<id>)` | None | Yes | `AccommodationService` (L1401, L1469, L1482, L1494, L1551) | `/cancel`, `/cancel/approve`, `/cancel/reject` | NOT_TESTED |
| ACC-08 | Reschedule requested / approved / declined | `AO_ADMIN`, `DEPARTMENT_USER`, Target & Orig Wardens | `"ao"`, Requester, Wardens / Dept HOD CC | `[NEC Services] Accommodation Reschedule ... (<id>)` | None | Yes | `AccommodationService` (L1665, L1749, L1762, L1774, L1792, L1804, L1862) | `/reschedule`, `/reschedule/approve`, `/reschedule/reject` | NOT_TESTED |
| ACC-09 | AO direct cancellation | `DEPARTMENT_USER` | Requester / Dept HOD CC | `[NEC Services] Accommodation Request Cancelled by AO Admin (<id>)` | None | Yes | `UnifiedRequestService` (L465) | `POST /api/requests/ACCOMMODATION/{id}/cancel` | NOT_TESTED |

---

### C. Transport Management (`TransportService`, `UnifiedRequestService`)

| ID | Trigger | Recipient Role | TO / CC | Subject / Template | Attachment | Browser Notif | Backend Method | API Endpoint | Status |
|---|---|---|---|---|---|---|---|---|---|
| TRN-01 | Transport request submitted | `DEPARTMENT_USER`, `TRANSPORT_ADMIN` | Requester, all `TRANSPORT_ADMIN` (`ao` + `mod_user`) / None | `[NEC Services] New Transport Request (<id>)` | None | Yes | `TransportService` (L577, L593) | `POST /api/transport/book` | NOT_TESTED |
| TRN-02 | Transport approved (Requester) | `DEPARTMENT_USER` | Requester / Dept HOD CC | `[NEC Services] Transport Request Approved (<id>)` | None | Yes | `TransportService` (L701) | `POST /api/transport/requests/{id}/approve` | NOT_TESTED |
| TRN-03 | Transport approved (Driver or AO fallback) | `DRIVER` or `AO_ADMIN` | `driverUser.getUserId()` if mapped, else `"ao"` / Dept HOD CC | `[NEC Services] Transport Trip Assigned` or `Transport Driver Dispatch Required (<id>)` | None | Yes | `TransportService` (L723, L734) | `POST /api/transport/requests/{id}/approve` | NOT_TESTED |
| TRN-04 | Transport rejected | `DEPARTMENT_USER` | Requester / Dept HOD CC | `[NEC Services] Transport Request Rejected (<id>)` | None | Yes | `TransportService` (L764) | `POST /api/transport/requests/{id}/reject` | NOT_TESTED |
| TRN-05 | AO direct cancellation | `DEPARTMENT_USER`, `TRANSPORT_ADMIN`, `DRIVER` | Requester, `TRANSPORT_ADMIN`, Driver (if any) / Dept HOD CC | `[NEC Services] Transport Request Cancelled (<id>)` | None | Yes | `UnifiedRequestService` (L520, L532, L554) | `POST /api/requests/TRANSPORT/{id}/cancel` | NOT_TESTED |

---

### D. Stationery Management (`StationeryService`, `UnifiedRequestService`)

| ID | Trigger | Recipient Role | TO / CC | Subject / Template | Attachment | Browser Notif | Backend Method | API Endpoint | Status |
|---|---|---|---|---|---|---|---|---|---|
| STN-01 | Stationery request submitted | `DEPARTMENT_USER`, `STATIONERY_ADMIN` | Requester, `STATIONERY_ADMIN` (`ao`) / **No CC** (Stationery excluded from CC) | `[NEC Services] New Stationery Request (<id>)` | None | Yes | `StationeryService` (L202, L214) | `POST /api/stationery/request` | NOT_TESTED |
| STN-02 | Approved / Rejected / Under Review / Ready / Collected | `DEPARTMENT_USER` | Requester / **No CC** (`"Stationery"` excluded in `resolveCcRecipients`) | `[NEC Services] Stationery ... (<id>)` | None | Yes | `StationeryService` (L320, L344, L368, L391, L414) | `/approve`, `/reject`, `/review`, `/ready`, `/collect` | NOT_TESTED |
| STN-03 | AO direct cancellation | `DEPARTMENT_USER` | Requester / **No CC** | `[NEC Services] Stationery Request Cancelled by AO Admin (<id>)` | None | Yes | `UnifiedRequestService` (L599) | `POST /api/requests/STATIONERY/{id}/cancel` | NOT_TESTED |

---

### E. Meals / Tea and Snacks (`MealService`, `UnifiedRequestService`)

| ID | Trigger | Recipient Role | TO / CC | Subject / Template | Attachment | Browser Notif | Backend Method | API Endpoint | Status |
|---|---|---|---|---|---|---|---|---|---|
| MLS-01 | Meal request submitted | `DEPARTMENT_USER`, `MEALS_ADMIN` | Requester, `MEALS_ADMIN` (`ao`) / None | `[NEC Services] New Meal Arrangement Request (<id>)` | None | Yes | `MealService` (L290, L306) | `POST /api/meals/book` | NOT_TESTED |
| MLS-02 | Meal approved | `DEPARTMENT_USER`, `CANTEEN_INCHARGE` (fallback `AO_ADMIN`) | Requester, Canteen user (or `"ao"` fallback) / Dept HOD CC | `[NEC Services] Meals Request Approved (<id>)` | None | Yes | `MealService` (L415, L432, L442) | `POST /api/meals/requests/{id}/approve` | NOT_TESTED |
| MLS-03 | Meal rejected | `DEPARTMENT_USER` | Requester / Dept HOD CC | `[NEC Services] Meals Request Rejected (<id>)` | None | Yes | `MealService` (L473) | `POST /api/meals/requests/{id}/reject` | NOT_TESTED |
| MLS-04 | AO direct cancellation | `DEPARTMENT_USER`, `MEALS_ADMIN`, `CANTEEN_INCHARGE` | Requester, `MEALS_ADMIN`, Canteen user (if present) / Dept HOD CC | `[NEC Services] Meals Request Cancelled (<id>)` | None | Yes | `UnifiedRequestService` (L635, L647, L663) | `POST /api/requests/MEALS/{id}/cancel` | NOT_TESTED |

---

### G. Maintenance / Electrical Issue Management (`ElectricalIssueService`)

| ID | Trigger | Recipient Role | TO / CC | Subject / Template | Attachment | Browser Notif | Backend Method | API Endpoint | Status |
|---|---|---|---|---|---|---|---|---|---|
| ELC-01 | Issue reported | Reporter role, `ELECTRICIAN`, `AO_ADMIN` (if unassigned) | Reporter, Assigned Electrician, or `"ao"` / **No CC** (`Electrical Service` excluded) | `[NEC Services] Electrical Issue Reported (<id>)` | None | Yes | `ElectricalIssueService` (L152, L164, L175) | `POST /api/electrical-issues` | NOT_TESTED |
| ELC-02 | Accepted / In Progress / Resolved / Rejected | Reporter role, `AO_ADMIN` (on resolved) | Reporter, `"ao"` / **No CC** | `[NEC Services] Electrical Issue ... (<id>)` | None | Yes | `ElectricalIssueService` (L332, L378, L458, L470, L522) | `/accept`, `/start`, `/complete`, `/reject` | NOT_TESTED |
| ELC-03 | Reopened / Reassigned / Cancelled | `ELECTRICIAN`, `AO_ADMIN`, Reporter role | Electrician, Prev Electrician, `"ao"`, Reporter / **No CC** | `[NEC Services] Electrical Issue ... (<id>)` | None | Yes | `ElectricalIssueService` (L578, L589, L662, L675, L689, L791, L803) | `/reopen`, `/reassign`, `/cancel` | NOT_TESTED |

---

### H. Authentication and Administration (`AuthService`, `AdminUserService`)

| ID | Trigger | Recipient Role | TO / CC | Subject / Template | Attachment | Browser Notif | Backend Method | API Endpoint | Status |
|---|---|---|---|---|---|---|---|---|---|
| AUTH-01 | Password reset requested | Any active user | User's email / **No CC** | `[NEC Services] Password Reset Request` | None | No | `AuthService.forgotPassword` -> `EmailService.sendPasswordResetEmailAsync` (L184) | `POST /api/auth/forgot-password` | NOT_TESTED |
| AUTH-02 | User creation / activation / deactivation / role or permission change / admin password reset | N/A | **Not Implemented** | N/A | None | No | `AdminUserService` | `/api/admin/users/**` | NOT_IMPLEMENTED |

---

### I. General Notifications & Test Endpoints (`AnnouncementController`, `NotificationController`, `AdminEmailTestController`)

| ID | Trigger | Recipient Role | TO / CC | Subject / Template | Attachment | Browser Notif | Backend Method | API Endpoint | Status |
|---|---|---|---|---|---|---|---|---|---|
| GEN-01 | Campus Announcement created | `"ALL"` | **ALL active users** (or all in `department`) / **No CC** | `[NEC Services] Campus Notice / New Campus Event: ...` | None | Yes | `AnnouncementController.createAnnouncement` (L45) | `POST /api/announcements` | NOT_TESTED (HIGH RISK: Bulk Email) |
| TST-01 | Admin test email | `AO_ADMIN` | Arbitrary `targetEmail` param / **No CC** | `[NEC Services] Test Email Notification (TEST-SEM-0001)` | None | No | `NotificationController.sendTestEmail` -> `EmailService.sendTestEmail` | `POST /api/notifications/test-email` | NOT_TESTED |
| TST-02 | Controlled PDF attachment test | `AO_ADMIN` | Allowlist only (`collegeservice2026@gmail.com`) / **No CC** | `[PRODUCTION TEST] NEC College Services - Render Apps Script PDF Attachment Relay Verification` | `NEC_Render_PDF_Test.pdf` | No | `AdminEmailTestController.dispatchTestAttachment` | `POST /api/admin/email/test-attachment` | NOT_TESTED (Disabled by default) |
