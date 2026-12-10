# Email Historical Delivery Audit (Read-Only)

**Collection:** `collegeservices_db.email_logs` (226 records) & `email_deduplication_claims` (70 `COMPLETED` records)  
**Date:** 2026-12-05  

---

## 1. Status & Provider Breakdown

| Status | Provider | Count | Interpretation |
|---|---|---:|---|
| `SMTP_ACCEPTED` | `APPS_SCRIPT` | 117 | Accepted by Google Apps Script HTTPS relay (`MailApp.sendEmail`). Does **not** prove inbox delivery. |
| `SENT` | `APPS_SCRIPT` | 83 | Legacy Apps Script success status (prior to `SMTP_ACCEPTED` naming). Does **not** prove inbox delivery. |
| `SMTP_ACCEPTED` | `SMTP` | 8 | Accepted by Gmail SMTP (`smtp.gmail.com:587`). Does **not** prove inbox delivery. |
| `SKIPPED_NO_RECIPIENTS` | `None` | 6 | `AO-SEM-0039`..`0044` (`Seminar Hall` / `REQUEST_APPROVED`) targeting `DEPARTMENT_HOD` for `dept='ADMIN'` (no HOD exists for `ADMIN`). |
| `FAILED` | `SMTP` | 12 | All 12 occurred on `2026-11-22` (10:06 and 11:36–11:37) with Gmail `550-5.4.5 Daily user sending limit exceeded`. |
| **Total** | | **226** | |

---

## 2. Service-Wise Breakdown

| Service | `SENT` | `SMTP_ACCEPTED` | `FAILED` | `SKIPPED_NO_RECIPIENTS` | Total |
|---|---:|---:|---:|---:|---:|
| Seminar Hall | 65 | 70 | 0 | 6 | 141 |
| Electrical Service | 5 | 21 | 12 | 0 | 38 |
| Generator Service | 6 | 13 | 0 | 0 | 19 |
| Seminar Equipment | 6 | 13 | 0 | 0 | 19 |
| Authentication | 1 | 3 | 0 | 0 | 4 |
| Seminar Hall Inspection | 0 | 3 | 0 | 0 | 3 |
| Snacks & Meals | 0 | 2 | 0 | 0 | 2 |
| **Total** | **83** | **125** | **12** | **6** | **226** |

---

## 3. Historical Failures & Unmatched Recipients

### A. All 12 Historical Failures (`2026-11-22`)
- **Provider:** `SMTP` (`smtp.gmail.com:587`)
- **Module / Service:** `Electrical Service` (`ECE-ELEC-0001`, `ECE-ELEC-0002`, `TEST-ELEC-AO-01`)
- **Accounts Affected:**
  - `a*@nrtec.in` (`ao`): 2 failures
  - `au***1@test.nec.edu` (unregistered test address): 6 failures
  - `au***2@test.nec.edu` (unregistered test address): 4 failures
- **Error:** `SMTPSendFailedException: 550-5.4.5 Daily user sending limit exceeded`

### B. Unmatched Historical Recipients (Not in Current `users` Collection)
- **Malformed/Truncated Legacy Addresses** (from early runs, now blocked by `EmailRecipientValidator`):
  - `pr***l@nrtec.i` (`SENT`: 2)
  - `ni***7@gmail.co` (`SENT`: 2)
  - `ta***u@gmail.co` (`SENT`: 2)
  - `bv***o@gmail.co` (`SENT`: 2)
  - `ra***8@gmail.co` (`SENT`: 2)
- **Test Fixture Addresses:** `au***1@test.nec.edu` (4 `SMTP_ACCEPTED`, 6 `FAILED`), `au***2@test.nec.edu` (2 `SMTP_ACCEPTED`, 4 `FAILED`).

### C. Deduplication Claims
- `email_deduplication_claims`: **70** records, all status `COMPLETED` (0 `IN_PROGRESS`, 0 `AMBIGUOUS`).
