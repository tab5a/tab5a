<div align="center">

# tabخa (طبخة)

**An Egypt-wide home-food & cloud-kitchen delivery and community platform — built with Kotlin, Spring Boot, and Jetpack Compose.**

![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-4479A1?style=for-the-badge&logo=mysql&logoColor=white)
![Firebase](https://img.shields.io/badge/Firebase-DD2C00?style=for-the-badge&logo=firebase&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?style=for-the-badge&logo=docker&logoColor=white)

</div>

---

## Overview

**tabخa** (*made with love for home chefs*) connects home cooks and cloud kitchens across Egypt with customers looking for authentic homemade meals. Customers can discover kitchens, browse categorized menus with live offers and dish customization, place orders, and interact through a social food community. Vendors manage onboarding, menus, availability, and analytics, while admins moderate applications, users, and content.

---

## Screenshots

**Customer**

<div align="center">
  <img src="docs/screenshots/02-home.png" width="24%" alt="Home / Discovery" />
  <img src="docs/screenshots/03-kitchen-profile.png" width="24%" alt="Kitchen Profile & Offers" />
  <img src="docs/screenshots/04-kitchen-menu.png" width="24%" alt="Kitchen Menu" />
  <img src="docs/screenshots/05-dish-detail.png" width="24%" alt="Dish Detail" />
</div>

<div align="center">
  <img src="docs/screenshots/06-cart.png" width="24%" alt="Cart & Checkout" />
  <img src="docs/screenshots/07-community.png" width="24%" alt="Food Community" />
  <img src="docs/screenshots/08-profile.png" width="24%" alt="User Profile" />
</div>

**Vendor & Admin**

<div align="center">
  <img src="docs/screenshots/11-vendor-dashboard.png" width="24%" alt="Vendor My Kitchen" />
  <img src="docs/screenshots/12-vendor-analytics.png" width="24%" alt="Vendor Analytics" />
  <img src="docs/screenshots/09-admin-dashboard.png" width="24%" alt="Admin Portal" />
  <img src="docs/screenshots/10-admin-users.png" width="24%" alt="Admin User Management" />
</div>

---

## Features

**Customer Discovery & Ordering**
- Browse popular home kitchens by category, rating, location, and followers
- View kitchen profiles with active discount offers, countdown timers, and categorized menus
- Customize dishes and add items to cart with live photo thumbnails and quantity controls
- Complete checkout with delivery details and Paymob / Cash on Delivery support
- Track order progress in real time

**Food Community & Profiles**
- Share recipes, kitchen hacks, and reviews with `Recommended` / `Not Recommended` verdict badges
- Full interactions: likes, bookmarks, comments, threaded replies, mentions, reposts, and quotes
- Live search across users and kitchens
- Public profiles, custom avatars, followers/following lists, and private account follow requests

**Vendor Tools**
- Vendor onboarding flow with private KYC document upload (streamed securely via backend endpoints)
- Manage dishes, offers, option groups, daily batch limits, kitchen hours, and availability
- Live order queue (accept, reject, update status)
- Analytics dashboard: revenue over time, repeat customer rate, new vs returning customers, and prep/delivery time breakdown

**Admin Dashboard**
- Approve or reject pending vendor applications with reviewer audit metadata
- User directory with ban/unban and role promotion/demotion controls
- Content moderation with full audit logging

---

## Tech Stack

| Layer | Technology |
|-------|------------|
| Backend | Kotlin 2.0, Spring Boot 3.3.5, Spring Data JPA, Spring Security (Firebase JWT) |
| Mobile | Android (Kotlin), Jetpack Compose, Material 3, Retrofit / OkHttp, Coil |
| Database & Storage | MySQL 8, Flyway Migrations, S3 / MinIO (local) |
| Auth & Payments | Firebase Authentication, Paymob |
| Testing & CI | JUnit 5, MockK, H2, JaCoCo, GitHub Actions |
| Deployment | Docker, Docker Compose |

---

## Project Structure

```text
tab5a/
├── backend/              # Spring Boot Kotlin API (identity, discovery, menu, cart, checkout, community, onboarding, image)
├── mobile/               # Android Jetpack Compose app (Customer, Vendor & Admin flows)
├── docs/                 # Specifications, design diagrams, and screenshots
├── scripts/              # Local dev startup scripts (run-dev.sh / run-dev.ps1)
├── docker-compose.yml    # Local MinIO S3-compatible object storage
└── docker-compose.prod.yml
```

---

## Running Locally

**Prerequisites:** Java 17+, Maven (wrapper included), Android Studio / SDK, Docker Desktop, MySQL 8+, Firebase credentials (`secrets/firebase-key.json` & `mobile/app/google-services.json`)

**Backend & Storage**

Copy `.env.example` to `backend/.env` and fill in your local credentials. To seed sample kitchens, menus, offers, community accounts, and carts:
```env
SEED_KITCHENS=true
SEED_FOLLOWS=true
SEED_FOLLOWS_TARGET_EMAIL=<your-email>
```

Then start MinIO, `adb reverse`, and the Spring Boot API:
```bash
chmod +x scripts/run-dev.sh
./scripts/run-dev.sh
```
API available at `http://localhost:8080` · MinIO console at `http://localhost:9001`

**Mobile**

Set your backend URL in `mobile/local.properties`:
```properties
# Android Emulator
BASE_URL=http://10.0.2.2:8080/

# Physical phone over adb reverse
# BASE_URL=http://127.0.0.1:8080/
```
Open `mobile/` in Android Studio and press **Run**.

**Tests**
```bash
# Backend (635 tests)
cd backend && ./mvnw test

# Mobile unit tests
gradle -p mobile :app:testDebugUnitTest
```

---

## Presentation

<div align="center">
  <a href="docs/presentation/tabkha-presentation.pdf">
    <img src="docs/presentation/cover-preview.png" width="75%" alt="tabخa Final Presentation Cover" />
  </a>
</div>

**18-slide final deck** — [Open full presentation (PDF)](docs/presentation/tabkha-presentation.pdf):
- **Product & Roles:** Home-cooked food & cloud kitchens across Alexandria for Customer, Vendor, and Admin flows
- **Requirements & Baselines:** `FR-AUTH`, `FR-KITCH`, `FR-CART`, `FR-ORD`, `FR-COMM`, `FR-ADM` with security, `< 1.0s` latency, and soft-delete / idempotent payment baselines
- **Delivery Summary:** **83 stories done** across **3 sprints** (Sprint 1: 14/14, Sprint 2: 33/33, Sprint 3: 36/36) and team story-point breakdown
- **Engineering Highlights:** Key PR review catches (`PR #28`, `PR #34`, `PR #13`) and lessons learned

---

## Authors

Abdelrahman Ibrahim · Ahmed Gabr · Esraa Abdelhay · Jana Rashed · Mohamed Abdullah · Nour Ahmed
