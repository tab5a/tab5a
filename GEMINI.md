# tab5a — Project Memory & Engineering/PM Standards

## 1. Project Overview & Tech Stack
- **Product:** Tab5a — Alexandria home-food & cloud-kitchen delivery/community platform (CSE322 Fall 2026).
- **Backend (`backend/`):** Kotlin 2.0, Spring Boot 3.3.5, Spring Data JPA, Spring Security (stateless Firebase JWT Bearer), MySQL + Flyway (`backend/src/main/resources/db/migration/`), MockK/JUnit5/H2.
  - Active modules on `develop`: `com.tab5a.backend.{identity,menu,security,config,common}`.
  - Schema migrations on `develop`: `V1__init_users` → `V5__create_menu_items_table`.
- **Mobile (`mobile/`):** Android Kotlin + Jetpack Compose (`com.tab5a.mobile.feature.{auth,menu}`).
  - **No web frontend exists in this repo** — all UI work (Customer, Vendor, Admin) targets Android mobile.
- **Docs (`docs/`):** `docs/specifications/` (SRS `.tex`/PDFs) & `docs/design_phase/` (ERD, class/component/sequence `.drawio`).
- **Security baseline:** Never commit credentials, API keys, or `backend/.env` secrets (`NFR-SEC-03`).

## 2. Permanent Tool IDs & Links
- **GitHub:** `https://github.com/tab5a/tab5a` | Primary integration branch: **`develop`**.
- **Jira:** Project key **`TAB`** | Agile Board ID **`36`** (`TAB board`) | Issue Types: `Epic`, `Story`, `Task`, `Bug`, `Subtask` | Components: none configured | Link Types: `Blocks`, `Relates`, `Duplicate`, `Cloners`.
- **Stitch UI:** Project ID **`16020082918180923403`** (`https://stitch.google.com/projects/16020082918180923403` — *Remix of Tab5a Food Delivery Mobile UI*, 28 screens, palette `#FF5A00` / `#FFB800` / `#10B981`).
- **Confluence (Space `T`):**
  - `7634945` — *Vendor Restaurant Page & Menu Management: Feature Design*
  - `7700485` — *Administration Engine*
  - `9797633` — *User & Access management functional requirements*
  - `7438347` — *Vendor Analytics* | `5472257` — *Cart & Checkout*
  - `12156929` — *Order Handling & Live Queue* | `11730946` — *Community & Profiles Engine*

## 3. Permanent Jira & PM Rules
- **Two-Phase Workflow:** Always run Read-Only Discovery → present Dry-Run Plan & Clarifications → apply Jira writes only after explicit user approval.
- **Additive-Only Guardrail (Strict):** Always read full existing Jira descriptions first; preserve 100% of teammate text & attachments verbatim at the top; append new specs/AC/DoD only below `---` under `### 📋 Structured Specification (Added)` / `### ✔️ Additional DoD Items`.
- **No Silent Destructive Changes:** Never change assignees, statuses, sprint assignments, or logged time without explicit approval; leave `Done` tickets untouched unless asked.
- **No Guessing Business Logic:** Flag ambiguities under `⚠️ Open Questions` instead of inventing behavior.
- **Subtask Splitting:** Split full-stack stories into prefixed subtasks: `[BE] ...`, `[FE] ...`, `[Infra] ...`, `[Contract / Sync] ...`.
- **Standard Labels:** Apply `type:feature` / `type:bug` / `type:enhancement` / `type:chore` + `layer:frontend` / `layer:backend` / `layer:fullstack` / `layer:infra-db` while keeping any existing teammate labels (`Backend`, `Frontend`).
- **Stitch UI & Screenshots:**
  - Target **Mobile** Stitch screens as primary (including **Mobile Admin screens**, citing Desktop Admin only as secondary context).
  - Always capture **real** rendered Stitch screens via Playwright (never generate fake/placeholder images), save as `<ISSUE-KEY>_<screen-slug>.png`, upload directly to every UI story & `[FE]` subtask via `jira_update_issue` (`attachments` / `attachments_base64`), and cite screen name + Stitch URL under `🎨 UI / Design Reference`.
  - Pure backend/infra issues explicitly state `UI Reference: N/A (Backend/Infra only)`.
- **Dependencies:** Create actual Jira `Blocks` links (`inward_issue_key = blocker`, `outward_issue_key = blocked`) for cross-story and `[BE]`/`[Infra]` → `[FE]` dependencies.
- **Sprint Context:** For PM/Jira/sprint sessions, also read [`docs/sprint-context.md`](docs/sprint-context.md).
- **Jira Conventions Cache:** Before creating or updating any Jira issues, read [`docs/jira-conventions.md`](docs/jira-conventions.md) first instead of querying Jira for historical tickets. Only call Jira search tools when checking for specific duplicate tickets or live sprint status, and append any newly created Epic to the Known Epics Index in `docs/jira-conventions.md`.
