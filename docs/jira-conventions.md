# tab5a — Jira Conventions & Quick Reference

> Cached project conventions for fast, consistent Jira ticket authoring without re-scanning historical issues.

## 1. Project Metadata & Field IDs

| Property | Value |
| :--- | :--- |
| **Project Key / Name** | `TAB` / `tab5a` |
| **Jira Base URL** | `https://abdalluhmohamed64.atlassian.net` |
| **Agile Board ID** | `36` (`TAB board`) |
| **Stitch Design Project** | `https://stitch.google.com/projects/16020082918180923403` |
| **Components** | None configured (`[]`) — use **Labels** exclusively |

**Issue Types (exact names & IDs):**
- `Epic` (`10047`) · `Story` (`10048`) · `Task` (`10050`) · `Bug` (`10049`) · `Subtask` (`10046` — never `Sub-task`)

**Key Fields & Custom Field IDs:**
- **Parent / Epic Link:** `parent` — pass `{"parent": "<EPIC_OR_STORY_KEY>"}` in `additional_fields` (used for both Story → Epic and Subtask → Story)
- **Story Point Estimate:** `customfield_10016` (number)
- **Sprint:** `customfield_10020`
- **Team:** `customfield_10001` (optional; usually unset; `Full Stack` ID: `2c8bd6f3-a2a4-4f90-8eb6-87962b745136`)
- **Start Date:** `customfield_10015` · **Flagged:** `customfield_10021`

## 2. Team Members

| Name | Jira Account ID | Parallel Track Role |
| :--- | :--- | :--- |
| **Mohamed Abdullah** | `712020:6380e95c-2fb3-4cbc-a817-f6c21c389768` | Fullstack (DB/BE or FE track) |
| **Ahmed Mohamed Elsayed Ali Gabr** | `712020:09aa01d7-1802-4433-9265-e435652c5439` | Fullstack (Infra/DB/BE or FE track) |
| **Jana Rashed** | `712020:ed45c26a-da3e-4567-bf28-c9669adf7079` | Fullstack (BE & FE) |
| **Nour Ahmed** | `712020:2ed746c9-e5b6-4f32-8588-65c4b1c2a810` | Fullstack (DB/BE & FE) |
| **Esraa Abdelhay** | `712020:a9177dcb-76f2-4c1f-852e-592c87c8ecfb` | Fullstack / Specs |

## 3. Hierarchy & Naming Conventions

- **Hierarchy:** `Epic` → `Story` → `Subtask`
- **Story Summary:** `<DOMAIN>-<NN> <Short imperative title>` (e.g., `FEED-01 Database Schema, Core Entities & API Contract`, `VEND-01 Submit application details`)
- **Subtask Summary:** Split cleanly for parallel DB/BE vs. FE execution using bracketed prefixes:
  - `[DB]` — Flyway migrations (`backend/src/main/resources/db/migration/`), constraints, indexes
  - `[BE]` — Spring Boot entities, services, endpoints & tests (`com.tab5a.backend`)
  - `[FE]` — Android Jetpack Compose UI, ViewModels, Paging & tests (`com.tab5a.mobile`)
  - `[Infra]` — AWS S3, IAM/env config, SDK setup
  - `[Contract / Sync]` — Shared REST DTOs, pagination & error codes aligned before parallel work

## 4. Labels & Scope Taxonomy

Jira Components are unused. Categorize every issue via **Labels**:
- **Scope / Layer:** `layer:infra-db` (Database/Infra) · `layer:backend` · `layer:frontend` · `layer:fullstack`
- **Work Type:** `type:feature` · `type:bug` · `type:enhancement` · `type:chore`
- **App View:** `customer-view` · `vendor-view`

## 5. Description & Acceptance Criteria Templates

### Story Template
```markdown
As a <role>, I want <capability>, so that <benefit>.

### 📋 Structured Specification
- **Work Type:** New Feature (`type:feature`) | **Scope / Layer:** <Full-Stack/Backend/Frontend/Database> (`layer:...`)
- **Context / Goal:** <concise goal>
- **Dependencies:** Blocked by `<KEY>` (if applicable)
- **Technical Scope:**
  - **DB/BE:** <schema, endpoints, validation, rules>
  - **FE:** <screens, state, interactions, edge cases>
- **Out of Scope:** <explicit exclusions>

### 🎨 UI / Design Reference
- **Stitch Screen:** `<screen name>` (or `N/A (Database / Backend only)`)
- **Stitch Link:** https://stitch.google.com/projects/16020082918180923403

### ✅ Acceptance Criteria & Acceptance Tests
- **Given** <precondition>, **When** <action>, **Then** <expected result>.

### ✔️ Definition of Done (DoD)
- All Acceptance Criteria and Acceptance Tests pass.
- Backend tests (`cd backend && ./mvnw test`) and/or Android tests pass; Flyway verified on MySQL/H2.
- PR targeting `develop` reviewed, approved, and merged cleanly.
```

### Subtask Template
```markdown
### 📋 <Database / Backend / Frontend / Contract> Scope (<DOMAIN>-<NN>)
- **Work Type:** New Feature (`type:feature`) | **Scope / Layer:** <Layer> (`layer:...`)
- **Goal:** <single actionable outcome>
- **Technical Scope (`<package or path>`):**
  - <bulleted implementation details>
- **UI Reference:** <Stitch screen + URL, or N/A (Backend/DB only)>

### ✅ Acceptance Criteria & Acceptance Tests
- **Given** <precondition>, **When** <action>, **Then** <expected result>.

### ✔️ DoD
- Unit/integration tests pass; PR approved & merged to `develop`.
```

## 6. Priorities, Estimation & Backlog Rules

- **Priority:** `High` for foundational schemas, blockers, and core feature paths; `Medium` for standard stories and subtasks.
- **Story Points (`customfield_10016`):** Fibonacci (`2`, `3`, `5`, `8`) on **Stories only**; leave Subtasks unset.
- **Backlog & Assignees:** Leave `Sprint` unset (Backlog) unless explicitly requested for an active sprint; leave new Stories/Subtasks **Unassigned** by default unless assignees are specified, enabling flexible parallel pickup across DB/BE and FE tracks.

## 7. Known Epics Index

| Key | Domain Prefix | Epic Title |
| :--- | :--- | :--- |
| `TAB-2` | `MENU` | Menu Management (Vendor) |
| `TAB-3` | `IMG` | Menu Images |
| `TAB-4` | — | Vendor Restaurant Page (Customer) |
| `TAB-31` | `ADM` | Admin dashboard (controlling the flow of the app) |
| `TAB-32` | — | Stock analytics for vendors |
| `TAB-33` | — | Vendor analytics dashboard |
| `TAB-37` | `AUTH` | User & Access Management |
| `TAB-52` | `VEND` | Vendor Onboarding |
| `TAB-169` | `DISC` | Kitchen Discovery |
| `TAB-170` | `KIT` | Kitchen Profile & Menu |
| `TAB-171` | `CART` | Cart & Checkout |
| `TAB-172` | `PROF` | Community Profile |
| `TAB-173` | — | App Shell |
| `TAB-281` | — | Vendor Kitchen Settings |
| `TAB-296` | `ORD` | Order Handling & Live Queue |
| `TAB-332` | `FEED` | Community Feed |
