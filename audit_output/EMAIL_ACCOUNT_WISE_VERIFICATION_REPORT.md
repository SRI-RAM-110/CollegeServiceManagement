# Email Account-Wise Verification Report (Read-Only)

**Database:** MongoDB Atlas `collegeservices_db` (Read-Only)  
**Date:** 2026-12-05  
**Total Registered Accounts:** 32 (32 Active, 0 Inactive)  

> **Note on Delivery Semantics:** `SMTP_ACCEPTED` and `SENT` in `email_logs` indicate relay/SMTP acceptance, **not** independent inbox delivery (`DELIVERY_CONFIRMED`). Accounts with `0` records in `email_logs` are marked `NO_HISTORICAL_RECORD` (not `FAILED`).

---

## 1. Complete 32-Account Verification Matrix

| User ID | Name | Email (Masked) | Active | Primary Role | Effective Roles | Service Permissions | Dept | Assigned Halls | Assigned Hostels | Eligibility | Routing Status | Hist. Records | Successful Dispatches | Failed | Last Email | Final Status |
|---|---|---|---|---|---|---|---|---|---|---|---|---:|---:|---:|---|---|
| `ao` | Mr. I. Sridhar | `a*@nrtec.in` | true | `DEPARTMENT_USER` | `DEPARTMENT_USER`, `TRANSPORT_ADMIN`, `STATIONERY_ADMIN`, `MEALS_ADMIN` | `TRANSPORT_ADMIN`, `STATIONERY_ADMIN`, `MEALS_ADMIN` | `ADMIN` | `[]` | `[]` | Eligible (via `userId="ao"` & `servicePermissions`) | **Incorrect** (missing `AO_ADMIN` when `recipientUserId=null`) | 36 | 34 (14 `SENT`, 20 `SMTP_ACCEPTED`) | 2 | 2026-12-05 10:41:22 (`SMTP_ACCEPTED`, SMTP) | **Partial** (Dispatch Only + 2 historical quota failures) |
| `PRINCIPAL001` | Dr. S. Venkateswarlu | `pr***l@nrtec.in` | true | `AO_ADMIN` | `AO_ADMIN` | `[]` | `ADMIN` | `[]` | `[]` | Eligible (non-operational `AO_ADMIN`) | Correct | 19 | 19 (12 `SENT`, 7 `SMTP_ACCEPTED`) | 0 | 2026-11-20 05:31:16 (`SMTP_ACCEPTED`, APPS_SCRIPT) | **Verified** (Dispatch Only) |
| `CREATOR001` | System Creator | `cr***r@nrtec.in` | true | `CREATOR` | `CREATOR` | `[]` | `ADMIN` | `[]` | `[]` | Eligible | Correct | 16 | 16 (14 `SENT`, 2 `SMTP_ACCEPTED`) | 0 | 2026-11-06 17:12:18 (`SMTP_ACCEPTED`, APPS_SCRIPT) | **Verified** (Dispatch Only) |
| `sriramsriram123654` | Soul finder | `sr***4@gmail.com` | true | `AO_ADMIN` | `AO_ADMIN` | `[]` | `CSE` | `[]` | `[]` | Excluded from `AO_ADMIN` & `ALL` broadcasts | Correct | 25 | 25 (18 `SENT`, 7 `SMTP_ACCEPTED`) | 0 | 2026-11-20 05:31:17 (`SMTP_ACCEPTED`, APPS_SCRIPT) | **Verified** (Dispatch Only) |
| `csehod` | Dr. S. N. Thirumala Rao | `cs***d@nrtec.in` | true | `DEPARTMENT_HOD` | `DEPARTMENT_HOD`, `DEPARTMENT_USER`, `SEMINAR_COORDINATOR` | `[]` | `CSE` | `["SH-1"]` | `[]` | Eligible | Correct | 9 | 9 (`SMTP_ACCEPTED`) | 0 | 2026-12-03 09:17:36 (`SMTP_ACCEPTED`, APPS_SCRIPT) | **Verified** (Dispatch Only) |
| `ecehod` | Dr. V. Venkata Rao | `ec***d@nrtec.in` | true | `DEPARTMENT_HOD` | `DEPARTMENT_HOD`, `DEPARTMENT_USER`, `SEMINAR_COORDINATOR` | `[]` | `ECE` | `["SH-2"]` | `[]` | Eligible | Correct | 4 | 4 (`SMTP_ACCEPTED`) | 0 | 2026-12-05 05:14:33 (`SMTP_ACCEPTED`, APPS_SCRIPT) | **Verified** (Dispatch Only) |
| `hodeee` | Dr. Shaik Mahammad Shareef | `ho***e@nrtec.in` | true | `DEPARTMENT_HOD` | `DEPARTMENT_HOD`, `DEPARTMENT_USER`, `ACCOMMODATION_ADMIN`, `BOYS_HOSTEL_ADMIN` | `ACCOMMODATION_ADMIN` | `EEE` | `[]` | `["Boys Hostel"]` | Eligible | Correct | 1 | 1 (`SMTP_ACCEPTED`) | 0 | 2026-11-06 17:12:23 (`SMTP_ACCEPTED`, APPS_SCRIPT) | **Verified** (Dispatch Only) |
| `mechhod` | Dr. B. Venkata Siva | `me***d@nrtec.in` | true | `DEPARTMENT_HOD` | `DEPARTMENT_HOD`, `DEPARTMENT_USER` | `[]` | `ME` | `[]` | `[]` | Eligible | Correct | 1 | 1 (`SMTP_ACCEPTED`) | 0 | 2026-11-06 17:12:16 (`SMTP_ACCEPTED`, APPS_SCRIPT) | **Verified** (Dispatch Only) |
| `civilhod` | Dr. P. Naga Sowjanya | `ci***d@nrtec.in` | true | `DEPARTMENT_HOD` | `DEPARTMENT_HOD`, `DEPARTMENT_USER` | `[]` | `CIVIL` | `[]` | `[]` | Eligible | Correct | 1 | 1 (`SMTP_ACCEPTED`) | 0 | 2026-11-06 17:12:13 (`SMTP_ACCEPTED`, APPS_SCRIPT) | **Verified** (Dispatch Only) |
| `mbahod` | Dr. Y. Anki Reddy | `mb***d@nrtec.in` | true | `DEPARTMENT_HOD` | `DEPARTMENT_HOD`, `DEPARTMENT_USER` | `[]` | `MBA` | `[]` | `[]` | Eligible | Correct | 1 | 1 (`SMTP_ACCEPTED`) | 0 | 2026-11-06 17:12:08 (`SMTP_ACCEPTED`, APPS_SCRIPT) | **Verified** (Dispatch Only) |
| `aihod` | Dr. B. Jhansi Vazram | `it***d@nrtec.in` | true | `DEPARTMENT_HOD` | `DEPARTMENT_HOD`, `DEPARTMENT_USER` | `[]` | `IT` | `[]` | `[]` | Eligible | Correct | 4 | 4 (3 `SENT`, 1 `SMTP_ACCEPTED`) | 0 | 2026-11-06 17:12:14 (`SMTP_ACCEPTED`, APPS_SCRIPT) | **Verified** (Dispatch Only) |
| `PHARM001` | Dr. J N Suresh Kumar | `ni***7@gmail.com` | true | `DEPARTMENT_HOD` | `DEPARTMENT_HOD`, `SEMINAR_COORDINATOR`, `DEPARTMENT_USER` | `[]` | `PHARM` | `["SH-5"]` | `[]` | Eligible | Correct | 4 | 4 (1 `SENT`, 3 `SMTP_ACCEPTED`) | 0 | 2026-11-16 09:56:45 (`SMTP_ACCEPTED`, APPS_SCRIPT) | **Verified** (Dispatch Only) |
| `aicsdshod` | Dr. V.V.A.S. Lakshmi | `ai***d@nrtec.in` | true | `DEPARTMENT_HOD` | `DEPARTMENT_HOD`, `DEPARTMENT_USER` | `[]` | `CSDS` | `[]` | `[]` | Eligible | Correct | 1 | 1 (`SMTP_ACCEPTED`) | 0 | 2026-11-06 17:12:26 (`SMTP_ACCEPTED`, APPS_SCRIPT) | **Verified** (Dispatch Only) |
| `seminarcoordinator5` | Dr. Ananda Oliveti | `tr***g@nrtec.in` | true | `SEMINAR_COORDINATOR` | `SEMINAR_COORDINATOR` | `[]` | `PLACEMENT OFFICER` | `["SH-3", "TH-1"]` | `[]` | Eligible | Correct | 10 | 10 (`SMTP_ACCEPTED`) | 0 | 2026-12-05 04:41:11 (`SMTP_ACCEPTED`, APPS_SCRIPT) | **Verified** (Dispatch Only) |
| `viceprincipal` | Dr. D. Suneel | `vi***l@nrtec.in` | true | `SEMINAR_COORDINATOR` | `SEMINAR_COORDINATOR` | `[]` | `ADMIN` | `["SH-4"]` | `[]` | Eligible | Correct | 11 | 11 (`SMTP_ACCEPTED`) | 0 | 2026-12-05 04:41:11 (`SMTP_ACCEPTED`, APPS_SCRIPT) | **Verified** (Dispatch Only) |
| `moturi` | Dr. Sireesha Moturi | `mo***i@nrtec.in` | true | `DEPARTMENT_USER` | `DEPARTMENT_USER`, `GIRLS_HOSTEL_ADMIN`, `ACCOMMODATION_ADMIN` | `ACCOMMODATION_ADMIN` | `CSE` | `[]` | `["Girls Hostel"]` | Eligible | Correct | 0 | 0 | 0 | None | **NO_HISTORICAL_RECORD** |
| `tandavakrishnaanumolu` | A.Tandava krishna | `ta***u@gmail.com` | true | `SEMINAR_TECHNICIAN` | `SEMINAR_TECHNICIAN` | `[]` | `null` | `["SH-4"]` | `[]` | Eligible | Correct | 14 | 14 (2 `SENT`, 12 `SMTP_ACCEPTED`) | 0 | 2026-12-05 04:41:11 (`SMTP_ACCEPTED`, APPS_SCRIPT) | **Verified** (Dispatch Only) |
| `mrs90003` | Mondithoka Ramesh | `m.***3@gmail.com` | true | `SEMINAR_TECHNICIAN` | `SEMINAR_TECHNICIAN` | `[]` | `null` | `["SH-2"]` | `[]` | Eligible | Correct | 0 | 0 | 0 | None | **NO_HISTORICAL_RECORD** |
| `mallavarapubrijesh` | Mallavarapu Brijesh | `ma***h@gmail.com` | true | `SEMINAR_TECHNICIAN` | `SEMINAR_TECHNICIAN` | `[]` | `TPO` | `["SH-3", "TH-1"]` | `[]` | Eligible | Correct | 3 | 3 (1 `SENT`, 2 `SMTP_ACCEPTED`) | 0 | 2026-11-12 08:52:54 (`SMTP_ACCEPTED`, APPS_SCRIPT) | **Verified** (Dispatch Only) |
| `knag1999` | K.NAGESWARA RAO | `kn***9@nrtec.in` | true | `SEMINAR_TECHNICIAN` | `SEMINAR_TECHNICIAN` | `[]` | `CSE` | `["SH-1"]` | `[]` | Eligible | Correct | 1 | 1 (`SENT`) | 0 | 2026-10-28 06:13:41 (`SENT`, APPS_SCRIPT) | **Verified** (Dispatch Only) |
| `kotabalasuvarna` | Kota Bala Suvarna | `ko***a@gmail.com` | true | `SEMINAR_TECHNICIAN` | `SEMINAR_TECHNICIAN` | `[]` | `PHARM` | `["SH-5"]` | `[]` | Eligible | Correct | 0 | 0 | 0 | None | **NO_HISTORICAL_RECORD** |
| `ravurisrinu28` | R SRINIVASA RAO | `ra***8@gmail.com` | true | `GENERATOR_OPERATOR` | `GENERATOR_OPERATOR` | `[]` | `null` | `[]` | `[]` | Eligible | Correct | 17 | 17 (4 `SENT`, 13 `SMTP_ACCEPTED`) | 0 | 2026-12-05 04:41:11 (`SMTP_ACCEPTED`, APPS_SCRIPT) | **Verified** (Dispatch Only) |
| `bvchsubbarao` | B V Ch Subbarao | `bv***o@gmail.com` | true | `ELECTRICIAN` | `ELECTRICIAN` | `[]` | `null` | `[]` | `[]` | Eligible | Correct | 16 | 16 (3 `SENT`, 13 `SMTP_ACCEPTED`) | 0 | 2026-12-05 04:41:11 (`SMTP_ACCEPTED`, APPS_SCRIPT) | **Verified** (Dispatch Only) |
| `electrician_user` | Campus Electrician | `ca***n@nec.edu.in` | true | `ELECTRICIAN` | `ELECTRICIAN` | `[]` | `null` | `[]` | `[]` | Synthetic test account | **Incorrect** (receives `ELECTRICIAN` broadcasts) | 0 | 0 | 0 | None | **NO_HISTORICAL_RECORD** |
| `dept_user_blocked` | Dept User Blocked | `de***d@nec.edu.in` | true | `DEPARTMENT_USER` | `DEPARTMENT_USER` | `[]` | `null` | `[]` | `[]` | Synthetic test account (excluded from `ALL`) | Correct | 0 | 0 | 0 | None | **NO_HISTORICAL_RECORD** |
| `gen_operator` | Generator Operator | `ge***r@nec.edu.in` | true | `GENERATOR_OPERATOR` | `GENERATOR_OPERATOR` | `[]` | `null` | `[]` | `[]` | Synthetic test account | **Incorrect** (receives `GENERATOR_OPERATOR` broadcasts) | 0 | 0 | 0 | None | **NO_HISTORICAL_RECORD** |
| `ao_user` | *null* | `ao***r@nrtec.edu` | true | `AO_ADMIN` | `AO_ADMIN` | `[]` | `null` | `[]` | `[]` | Synthetic test account | **Uncertain** (matches non-op `AO_ADMIN` broadcasts) | 0 | 0 | 0 | None | **NO_HISTORICAL_RECORD** |
| `creator_user` | *null* | `cr***r@nrtec.edu` | true | `CREATOR` | `CREATOR` | `[]` | `null` | `[]` | `[]` | Synthetic test account | **Uncertain** (matches `CREATOR` broadcasts) | 0 | 0 | 0 | None | **NO_HISTORICAL_RECORD** |
| `mod_user` | *null* | `mo***r@nrtec.edu` | true | `SEMINAR_ADMIN` | `SEMINAR_ADMIN`, `TRANSPORT_ADMIN`, `DEPARTMENT_USER` | `[]` | `null` | `[]` | `[]` | Synthetic test account | **Incorrect** (receives `TRANSPORT_ADMIN` & `SEMINAR_ADMIN` broadcasts) | 0 | 0 | 0 | None | **NO_HISTORICAL_RECORD** |
| `super_ao_user` | *null* | `su***r@nrtec.edu` | true | `AO_ADMIN` | `AO_ADMIN`, `CREATOR` | `[]` | `null` | `[]` | `[]` | Synthetic test account | **Uncertain** (matches non-op `AO_ADMIN` & `CREATOR`) | 0 | 0 | 0 | None | **NO_HISTORICAL_RECORD** |
| `ao_seminar_admin` | *null* | `ao***n@nrtec.edu` | true | `AO_ADMIN` | `AO_ADMIN`, `SEMINAR_ADMIN` | `[]` | `null` | `[]` | `[]` | Synthetic test account | **Uncertain** (matches `SEMINAR_ADMIN` & non-op `AO_ADMIN`) | 0 | 0 | 0 | None | **NO_HISTORICAL_RECORD** |
| `creator_seminar_user` | *null* | `cr***r@nrtec.edu` | true | `CREATOR` | `CREATOR`, `SEMINAR_ADMIN` | `[]` | `null` | `[]` | `[]` | Synthetic test account | **Uncertain** (matches `CREATOR` & `SEMINAR_ADMIN`) | 0 | 0 | 0 | None | **NO_HISTORICAL_RECORD** |

---

## 2. Inactive Accounts
- **0 inactive accounts** in `collegeservices_db.users` (all 32 accounts have `active: true`).
