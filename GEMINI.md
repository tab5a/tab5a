# tab5a — Project Memory & Engineering/PM Standards

## 1. Project Overview & Tech Stack
- **Product:** Tab5a — Egypt-wide home-food & cloud-kitchen delivery/community platform (CSE322 Fall 2026). Tagline: *tab5a. made with love for home chefs*.
- **Backend (`backend/`):** Kotlin 2.0, Spring Boot 3.3.5, Spring Data JPA, Spring Security (stateless Firebase JWT Bearer), MySQL + Flyway (`backend/src/main/resources/db/migration/`), MockK/JUnit5/H2.
  - Active modules on `develop`: `com.tab5a.backend.{identity,menu,onboarding,discovery,cart,checkout,community,image,security,config,common}`.
  - Schema migrations: `V1__init_users` → `V25__add_profile_fields_and_post_title`.
- **Mobile (`mobile/`):** Android Kotlin + Jetpack Compose (`com.tab5a.mobile.feature.{auth,admin,onboarding,discovery,kitchen,menu,cart,checkout,profile}`).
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

## 4. Engineering Conventions & Known Pitfalls
- **Local Dev & Commands:**
  - Start local backend + MinIO + ADB reverse forwarding via `.\scripts\run-dev.ps1`.
  - **Mobile `BASE_URL`:** Override per machine in gitignored `mobile/local.properties` (`BASE_URL=http://<LAN-IP>:8080/`); `mobile/app/build.gradle.kts` exposes `BuildConfig.BASE_URL` (fallback `http://10.0.2.2:8080/`). Debug builds allow cleartext HTTP via `mobile/app/src/debug/res/xml/network_security_config.xml`.
  - **Gradle wrapper jar missing:** Root `.gitignore` ignores `*.jar`, so `mobile/gradle/wrapper/gradle-wrapper.jar` is absent and `.\gradlew` fails; run the cached `gradle.bat` under `$env:USERPROFILE\.gradle\wrapper\dists\` (with `-p mobile --no-daemon --offline`) or build from IntelliJ/Android Studio.
  - **PowerShell Maven flags:** Always quote `-D` arguments containing dots (e.g., `"-Dtest=Foo*,Bar*"`), and preserve `$LASTEXITCODE` before `Pop-Location`.
- **Simulations & Mocks (Backend):** Never branch on runtime `if (isSimulated)` flags inside business logic. Isolate external-service simulations behind an interface and Spring profiles (`@Profile("!prod & !<live-profile>")` for mocks and dev-only controllers; `@Profile("prod | <live-profile>")` for live beans that fail fast on missing credentials). *(Note: `PaymobIntentionService` predates this convention.)*
- **Private Media Serving:** Physical devices connect to the backend over LAN while MinIO listens on `localhost:9000`. Do not return presigned MinIO URLs for private buckets (e.g., `tab5a-vendor-kyc`); stream bytes through authenticated backend endpoints (`Cache-Control: private, no-store`, `X-Content-Type-Options: nosniff`) and load in Compose via Coil using `ApiClient.httpClient` with `CachePolicy.DISABLED` disk cache.
- **Flyway & H2 Compatibility:** Never modify already-applied migrations (Spring Boot 3.3 ignores `spring.flyway.repair: true`, causing checksum failures on MySQL). Leave `V22__add_delivery_coords_to_orders.sql` untouched even though its multi-column `ALTER TABLE` breaks H2 MySQL mode. In **new** migrations, write one `ALTER TABLE ... ADD COLUMN` statement per column for H2 compatibility.
- **Test-Only Spring Controllers:** Annotate dummy controllers inside `src/test` with `@TestComponent` and pull them in via explicit `@Import(...)` so `@SpringBootTest` scanning does not hit ambiguous route mappings.
- **Android Process Death on Camera/Picker Flows:** Launching the system camera can kill the background app process. Persist critical multi-step `ViewModel` draft state (e.g., verification/upload IDs) in `SavedStateHandle`—and declare a public `(SavedStateHandle)` secondary constructor when using `ComponentActivity.by viewModels()` (`SavedStateViewModelFactory`).
- **Local Dev Seeders:** Gate sample-data `ApplicationRunner`s behind `@Profile("!prod & !test")` and an explicit opt-in `@ConditionalOnProperty(name = ["app.<area>.seed-<name>"], havingValue = "true", matchIfMissing = false)` (e.g., `CommunitySeedRunner` with `SEED_FOLLOWS` / `SEED_FOLLOWS_TARGET_EMAIL`). Make them `@Transactional` and idempotent, and recompute any denormalized counters.
- **Profile Internal Back Stack:** The Profile tab uses a self-contained back stack (`ProfileFlow` + `ProfileRoute` + `ProfileRouteStackSaver`) for Edit Profile, Followers/Following lists, and Public Profile so `CustomerMainShell` stays minimal. `EditProfileViewModel` is scoped via `ViewModelProvider(activity)` with a real `SavedStateHandle`.
- **Profile Avatar Storage:** Avatars are validated via `ImageValidationService` (JPEG/PNG only, ≤ 5 MB, 400×400–4000×4000), center-cropped to square via `ImageProcessingService.processAvatar` (512 px display JPEG), and stored in the public bucket under `profile-images/{userId}/{uuid}.jpg`. Previous keys are deleted in `TransactionSynchronization.afterCommit`, and newly uploaded keys are cleaned up if the transaction rolls back.
