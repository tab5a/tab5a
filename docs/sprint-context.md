# Tab5a — Active Sprint Context (PM / Jira Reference)

> Read during PM, Scrum, or Jira sessions only. Last synced: `2026-11-30`.

## 1. Current Sprint: `TAB Sprint 2`
- **Sprint ID:** `71` | **Board:** `36` | **Window:** `2026-11-29` → `2026-12-05`
- **Goal:** Vendor menu management, menu images, vendor onboarding, admin dashboard controls, and initial customer GUI alignment.

### Active Epics & Ticket Ranges
| Epic | Name | Owner | Sprint 2 Stories | Subtasks | Approved Sprint 2 Scope Notes |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `TAB-2` | Menu Management (Vendor) | Jana Rashed | `TAB-5`–`TAB-14` (`MENU-01`–`10`) | `TAB-110`–`150` | `TAB-14` (`MENU-10`) is **Done**; `TAB-5`/`6` In Review/Progress. |
| `TAB-3` | Menu Images | *Unassigned* | `TAB-15`–`TAB-19` (`IMG-01`–`05`) | `TAB-151`–`159` | 5 MB limit enforced (Stitch mockup copy says 10 MB — follow 5 MB spec). |
| `TAB-52` | Vendor Onboarding | *Unassigned* | `TAB-53`, `55`, `56`, `58` (`VEND-01/03/04/06`) | `TAB-160`–`168` | `TAB-53` scoped to form/text only (`TAB-54` doc uploads in backlog). Clean split: `TAB-56` owns queue/detail `GET` + list UI. |
| `TAB-31` | Admin Dashboard | Abdelrahman Ibrahim | `TAB-60`, `61`, `64`, `66`–`68` (`ADM-01`–`06`) | `TAB-98`–`109` | Target Mobile Admin UI. Clean split: `TAB-60` Approve, `TAB-61` Reject. `TAB-64` scoped to **Menu Items + `audit_log` only** (Posts/Reviews Out of Scope). `TAB-66` reuses Sprint 1 `AdminUserController` ban/promote/demote. |
| `TAB-37` | User & Access Management | *Unassigned* | *(Epic misplaced in Sprint 2)* | — | All 14 children (`TAB-38`–`51`, `AUTH-01`–`14`) are **Done**. |

## 2. Open Business Logic Questions (Do Not Assume)
1. **Soft-Delete S3 Cleanup (`TAB-7` vs `TAB-18` / `TAB-158`):** Keep S3 image when a menu item is soft-deleted (preserving past order thumbnails) or delete immediately (past orders show `IMG-05` placeholder)?
2. **S3 Environment Setup (`TAB-16` / `TAB-153`):** Local MinIO for dev + AWS S3 for prod, or AWS S3 directly? Who owns AWS bucket & IAM credentials?
3. **Applicant Decision Notifications (`TAB-58` / `TAB-167`):** Deliver via In-App + Email, Firebase FCM Push (requires new `device_tokens` table), or all?
4. **Vendor Role Promotion (`TAB-60` / `TAB-108`):** Update single `User.role = VENDOR` (`User.kt`) or migrate to `user_roles` join table (Confluence `9797633` spec)?
- *Minor open items:* `TAB-9` category enum vs DB table; `TAB-8` canonical `isSoldOut`/`isAvailable` field; `TAB-17` target display/thumbnail pixel dimensions; `TAB-55` placement of status tracker card (inside `Become a Vendor` vs `User Profile`).

## 3. Stitch UI Screen → Jira Mapping (`16020082918180923403`)
| Stitch Screen Name | Role / Target | Mapped Jira Epics & Keys |
| :--- | :--- | :--- |
| `tab5a - Add / Edit Dish` | Vendor Mobile (Primary) | `TAB-2` (`TAB-5`, `6`, `9`, `10`, `13`), `TAB-3` (`TAB-15`) |
| `tab5a - Vendor Mode (My Kitchen Admin)` | Vendor Mobile (Primary) | `TAB-2` (`TAB-5`–`14`), `TAB-3` (`TAB-17`, `19`) |
| `Mama's Kitchen - Profile & Menu` | Customer Mobile (Primary) | `TAB-2` (`TAB-8`, `10`), `TAB-3` (`TAB-17`, `19`) |
| `tab5a - Become a Vendor` | Customer Mobile (Primary) | `TAB-52` (`TAB-53`, `55`, `58`) |
| `tab5a - User Profile Screen` | Customer Mobile (Context) | `TAB-52` (`TAB-55`, `58`) |
| `tab5a - Log In Screen` *(Admin Portal Access)* | Auth / Admin Entry | `TAB-31` (`TAB-68`) |
| `tab5a Admin - Platform Health (Mobile)` | Admin Mobile (Primary; Desktop: `Overview & Platform Health`) | `TAB-31` (`TAB-68`) |
| `tab5a Admin - Vendor Applications (Mobile)` | Admin Mobile (Primary; Desktop: `Vendor Applications`) | `TAB-52` (`TAB-56`), `TAB-31` (`TAB-60`, `61`, `67`) |
| `tab5a Admin - Content Moderation (Mobile)` | Admin Mobile (Primary; Desktop: `Content Moderation & Menus`) | `TAB-31` (`TAB-64`) |
| `tab5a Admin - User Management (Mobile)` | Admin Mobile (Primary; Desktop: `User Management & Safety`) | `TAB-31` (`TAB-66`) |

## 4. Critical Path & Pending Hygiene Actions
- **Wave 0 (Start Immediately):**
  - **`TAB-53` (`TAB-160`→`161`)** — #1 sprint bottleneck; unblocks `TAB-55`, `56`, `60`, `61`, `12`.
  - **`TAB-16` (`TAB-153`→`154`)** & **`TAB-15` (`TAB-151`)** — unblocks `TAB-17`, `18`.
  - Finish in-flight: `TAB-5`, `TAB-6` (Jana); `TAB-98`→`TAB-68`, `TAB-102`→`TAB-66` (Abdelrahman).
- **Wave 1:** `TAB-7/8/10/13`; `TAB-17/18/19`; `TAB-55/56` → `TAB-60/61`; `TAB-64`.
- **Wave 2:** `TAB-12`, `TAB-67`, `TAB-58`.
- **Pending Cleanup (Needs Manual/Approved Action):**
  - Assign owners & Story Points to `TAB-15`–`19`, `TAB-53`, `55`, `56`, `58`; add Story Points to `TAB-60`, `61`, `64`.
  - Remove misplaced Epic `TAB-37` from Sprint 2 & transition to `Done`.
  - Optionally assign `TAB-102`–`109` to Abdelrahman Ibrahim to match parent stories.
