# Business Policy Owner Approval Record

**Project:** NEC College Department Services Management System  
**Branch:** `audit/phase4-security-remediation`  
**Status:** **OUT OF SCOPE (USERS & ROLES FROZEN BY OWNER)** — *The project owner has instructed that all existing users, accounts, roles, permissions, and HOD reporting policy remain frozen as-is. No policies were changed and no production roles were modified.*

---

## Decision A: Multi-Role HOD Reporting Scope (`csehod`, `hodeee`)

- **Current Implemented Behavior (Policy A — Preserved):**
  - Pure `DEPARTMENT_HOD` accounts see all 5 services strictly scoped to their own department (`isDeptUser = !isAO && !isServiceAdmin && !isSemCoord`).
  - Multi-role HOD accounts (`csehod`: `DEPARTMENT_HOD + SEMINAR_COORDINATOR`; `hodeee`: `DEPARTMENT_HOD + ACCOMMODATION_ADMIN + BOYS_HOSTEL_ADMIN`) are treated as service/hall/hostel-scoped and do **not** automatically receive cross-service own-department reports.
- **Alternative (Policy B — Not Implemented):**
  - Union the HOD's own-department scope across all 5 services with their assigned service, hall, or hostel administrator scope.
- **Owner Decision Required:**
  - [ ] Keep **Policy A** (strict service/hall isolation for multi-role accounts)
  - [ ] Approve **Policy B** (union own-department across all 5 services + assigned admin scope)

---

## Decision B: Authoritative `AO_ADMIN` Account Confirmation

- **Current Finding:** `ao@nrtec.in` has been used as a target recipient in electrical notifications, and the existing audit flagged a missing/unconfirmed `AO_ADMIN` role assignment in production.
- **Owner Decision Required:**
  - Confirm the exact existing `userId` / account authorized to hold `AO_ADMIN` in production Atlas (do not invent or auto-promote an account):  
    `Authorized AO_ADMIN userId: __________________________`

---

## Decision C: Remediation of Two `ao@nrtec.in` Deduplication Claims

- **Affected Claims:** `ECE-ELEC-0003:GENERAL_NOTIFICATION:ao@nrtec.in` and `ECE-ELEC-0004:GENERAL_NOTIFICATION:ao@nrtec.in` (expiring via 30-day TTL on `2027-01-04`).
- **Owner Decision Required:**
  - [ ] Authorize Atlas admin deletion of these 2 exact `_id`s (and optionally the 6 `@test.nec.edu` / `TEST-ELEC-AO-01` test claim `_id`s)
  - [ ] Allow automatic 30-day TTL expiration without manual intervention
