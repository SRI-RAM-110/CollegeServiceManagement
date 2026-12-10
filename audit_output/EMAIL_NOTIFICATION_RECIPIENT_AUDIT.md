# Email Notification Recipient Audit (MongoDB Atlas Preflight)

**Database:** MongoDB Atlas `collegeservices_db` (Read-Only Inspection)  
**Total Users in Atlas:** 32 (all `active: true`)  
**Date:** 2026-12-05  

---

## 1. Role-Wise Recipient Resolution Summary

| Role / Function | Atlas User(s) | Email(s) | Derivation Mechanism | Status / Findings |
|---|---|---|---|---|
| **AO (Operational)** | `ao` (Mr. I. Sridhar) | `ao@nrtec.in` | `userId="ao"` direct lookup when `recipientUserId="ao"` | **DEFECT:** `ao` has `role="DEPARTMENT_USER"` and `servicePermissions=["TRANSPORT_ADMIN","STATIONERY_ADMIN","MEALS_ADMIN"]`, but **lacks `AO_ADMIN`**. Any call with `recipientRole="AO_ADMIN"` and `recipientUserId=null` returns **0 recipients** due to `EmailService` L497-501 filtering! |
| **Principal** | `PRINCIPAL001` (Dr. S. Venkateswarlu) | `principal@nrtec.in` | `role="AO_ADMIN"` | Excluded from operational `AO_ADMIN` workflows (`EmailService.isOperationalWorkflow`); receives non-operational `AO_ADMIN` alerts. |
| **Developer / Test AO** | `sriramsriram123654` | `sriramsriram123654@gmail.com` | `role="AO_ADMIN"` | Excluded from both operational and non-operational `AO_ADMIN` broadcasts (`EmailService` L500, L506). |
| **Synthetic Test Accounts in Atlas** | `ao_user`, `creator_user`, `mod_user`, `super_ao_user`, `ao_seminar_admin`, `creator_seminar_user`, `electrician_user`, `dept_user_blocked`, `gen_operator` | `*@nrtec.edu`, `*@nec.edu.in` | `roles` | **DEFECT:** `mod_user@nrtec.edu` has `TRANSPORT_ADMIN` and receives Transport Admin emails! `electrician_user@nec.edu.in` and `gen_operator@nec.edu.in` receive Electrician/Generator broadcasts! |
| **Seminar Coordinators** | `csehod` (`SH-1`), `ecehod` (`SH-2`), `seminarcoordinator5` (`SH-3, TH-1`), `viceprincipal` (`SH-4`), `PHARM001` (`SH-5`) | `csehod@nrtec.in`, `ecehod@nrtec.in`, `training@nrtec.in`, `viceprincipal@nrtec.in`, `nipsprincipal07@gmail.com` | `User.assignedHallIds` + `SEMINAR_COORDINATOR` | Resolved via `SeminarService.getCoordinatorUserIdsForHall(hall)`. Note: `seminar_halls` documents all have `coordinatorUserId: null`, `coordinatorIds: null`, `ccEmails: []/null`. |
| **Seminar Technicians** | `knag1999` (`SH-1`), `mrs90003` (`SH-2`), `mallavarapubrijesh` (`SH-3, TH-1`), `tandavakrishnaanumolu` (`SH-4`), `kotabalasuvarna` (`SH-5`) | Verified in Atlas | `User.assignedHallIds` + `SEMINAR_TECHNICIAN` | All 6 halls covered. |
| **Department HODs** | 9 HODs (`CSE`, `ECE`, `EEE`, `ME`, `CIVIL`, `IT`, `MBA`, `PHARM`, `CSDS`) | `csehod@nrtec.in`, `ecehod@nrtec.in`, `hodeee@nrtec.in`, `mechhod@nrtec.in`, `civilhod@nrtec.in`, `ithod@nrtec.in`, `mbahod@nrtec.in`, `nipsprincipal07@gmail.com`, `aicsdshod@nrtec.in` | `DEPARTMENT_HOD` + `normalizeDepartmentCode` | **SKIPPED_NO_RECIPIENTS** observed 6 times in `email_logs` when `ADMIN` dept bookings (`AO-SEM-0039..0044`) were approved, because no `DEPARTMENT_HOD` exists for `ADMIN`. |
| **Boys Hostel Admin** | `hodeee` (Dr. Shaik Mahammad Shareef) | `hodeee@nrtec.in` | `assignedHostels: ["Boys Hostel"]` -> `getEffectiveRoles()` derives `BOYS_HOSTEL_ADMIN` | Operational routing verified. |
| **Girls Hostel Admin** | `moturi` (Dr. Sireesha Moturi) | `moturi@nrtec.in` | `roles: [..., "GIRLS_HOSTEL_ADMIN"]` + `assignedHostels: ["Girls Hostel"]` | Operational routing verified. |
| **Transport Admin** | `ao` + `mod_user` (synthetic) | `ao@nrtec.in`, `mod_user@nrtec.edu` | `servicePermissions` / `roles` | `mod_user@nrtec.edu` is a synthetic account that will receive live Transport Admin emails. |
| **Stationery Admin** | `ao` | `ao@nrtec.in` | `servicePermissions: ["STATIONERY_ADMIN"]` | Verified. |
| **Meals Admin** | `ao` | `ao@nrtec.in` | `servicePermissions: ["MEALS_ADMIN"]` | Verified. |
| **Canteen Incharge** | **NONE** | None | `CANTEEN_INCHARGE` | **MISSING:** 0 users in Atlas; `MealService` falls back to `ao`. |
| **Drivers** | **NONE** | None | `DRIVER` / `Vehicle.driverUserId` | **MISSING:** 0 `DRIVER` users in Atlas; all 5 `vehicles` (`V-01..V-05`) have `driverUserId: null`. `TransportService` falls back to `ao`. |
| **Electrician** | `bvchsubbarao` + `electrician_user` | `bvchsubbarao@gmail.com`, `campus.electrician@nec.edu.in` | `ELECTRICIAN` | Synthetic `electrician_user` also receives broadcasts. |
| **Generator Operator** | `ravurisrinu28` + `gen_operator` | `ravurisrinu28@gmail.com`, `gen.operator@nec.edu.in` | `GENERATOR_OPERATOR` | Synthetic `gen_operator` also receives broadcasts. |

---

## 2. Historical `email_logs` Analysis in Atlas

- `SMTP_ACCEPTED` (`APPS_SCRIPT`): 117
- `SENT` (`APPS_SCRIPT`): 83
- `SMTP_ACCEPTED` (`SMTP`): 8
- `SKIPPED_NO_RECIPIENTS`: 6 (all `DEPARTMENT_HOD` for `dept='ADMIN'` on `AO-SEM-0039..0044`)
- `FAILED` (`SMTP`): 12 (all on `2026-11-22` with `550-5.4.5 Daily user sending limit exceeded` for Gmail SMTP)
