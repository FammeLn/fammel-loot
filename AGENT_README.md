# Agent Context & Project Overview

This document provides a high-level technical summary of the `fammel-loot` project to assist AI agents and developers in quickly understanding the architecture, logic, and recent changes without parsing the entire codebase.

## 🛠 Tech Stack
- **Language:** Scala 2.13
- **Framework:** Akka HTTP (Web Server), Slick (Database Access)
- **Database:** PostgreSQL
- **Infrastructure:** Azure Container Apps, Bicep, Docker
- **Frontend:** Static HTML/JS (served via Nginx)

## 📂 Key Architecture Components

### 1. Backend (`src/main/scala/com/gacha/`)
- **`routes/GachaRoutes.scala`**: Defines the REST API endpoints.
    - **Security**: Implements `authenticated` and `authenticatedId` directives.
    - **Anti-Cheat**: Enforces dynamic cooldowns for game rewards (`/api/games/*/reward`).
- **`services/UserService.scala`**: Core business logic.
    - **Auth**: Uses in-memory `TrieMap` for session management (`Token -> UserId`).
    - **Optimization**: Validates tokens and cooldowns in memory *before* hitting the database to prevent DoS.
    - **State**: Manages `pendingRegistrations` and `gameCooldowns`.
- **`services/GachaService.scala`**: Gacha mechanics.
    - **Logic**: Handles probability, "Pity" system (guaranteed legendary), and soft pity.
- **`models/`**: Case classes for DTOs and Slick Tables (`Tables.scala`).

### 2. Database Schema
- **`users`**: User profile, currency, level, XP, role (USER/ADMIN).
- **`items`**: Gacha items (Common, Rare, Epic, Legendary).
- **`user_collection`**: Many-to-many link between Users and Items (with quantity).
- **`pull_history`**: Logs every gacha pull for Pity calculation and history.
- **`game_scores`**: Leaderboard data for mini-games.

### 3. Infrastructure (`infra/`)
- **`main.bicep`**: Azure entry point.
- **`resources.bicep`**: Defines Container Apps, PostgreSQL, and Container Registry.
- **`azure.yaml`**: Configuration for `azd` (Azure Developer CLI).

## 🛡️ Security & Anti-Cheat Mechanisms
1.  **In-Memory Rate Limiting**:
    - `UserService` keeps track of `(UserId, GameType) -> LastClaimedAt`.
    - Checks are performed in RAM (`TrieMap`) to protect the DB from spam attacks.
2.  **Dynamic Cooldowns**:
    - Reward endpoints calculate required time based on the score submitted (e.g., 50 points in Flappy Bird = ~75s wait).
    - Prevents script-based farming by enforcing realistic gameplay duration.
3.  **Token Auth**:
    - Bearer tokens are mapped to User IDs in memory for fast lookup.

## 🚀 Recent Critical Fixes
- **Leaderboard Logic**: Fixed leaderboard to show unique users with their best scores. Implemented in-memory aggregation (fetch top 500 -> group by user -> take max) to bypass complex SQL grouping issues in Slick.
- **Performance (Registration)**: Wrapped Azure Email Service calls in `blocking { ... }` to prevent thread starvation. Registration time reduced from ~5s to <1s.
- **Performance (Gacha)**: Refactored `processGachaPull` to use batch inserts and single-transaction updates. 10-pulls now execute in one DB round-trip instead of ~25.
- **Collection Persistence**: Fixed bug where `addToCollection` DB action was created but not run.
- **Domain Config**: Added support for `www` subdomain in Bicep.
- **DoS Protection**: Optimized `GachaRoutes` to check auth and cooldowns in memory before any DB IO.

## 🎨 UI & Performance Overhaul (25.11.2025)
**Visual Redesign**:
- **Theme**: "Deep Space" aesthetic with animated gradient backgrounds and glassmorphism.
- **UX**: Added loading states, smooth transitions, and responsive layouts.
- **Assets**: Added custom favicon (`camel.png`).
- **Snake Game**: Complete rewrite of `snake.js`. Added 60 FPS loop (`requestAnimationFrame`), smooth interpolation, input buffering, and improved visual models.

**Backend Optimization**:
- **Async Email**: Decoupled email sending from the main HTTP thread pool.
- **Batch Processing**: Optimized Gacha logic to handle bulk operations efficiently.
- **Leaderboard**: Optimized aggregation logic to ensure correct ranking of unique users.

## 🚨 Incident Response Log (25.11.2025)
**Incident**: User ID 2 identified as a hacker (abnormal stats/currency).
**Resolution**:
- **Action**: Manual database cleanup via Azure Console.
- **Scope**:
    - Reset User ID 2 stats (Currency: 1600, Level: 1, XP: 0).
    - Deleted User ID 2 collection and pull history.
    - Truncated `game_scores` table (Global Leaderboard Reset).
- **Scripts**: SQL scripts saved in `admin/reset_hacker.sql` for future reference.

## ⚠️ Known Constraints
- **Frontend Security**: Game logic runs in the browser (JS). Absolute protection against modified clients is impossible; server-side sanity checks (cooldowns, caps) are the primary defense.

## 🔮 Future Roadmap
- **Admin Panel Overhaul**: The current admin interface is basic. Needs a significant UX/UI upgrade, better filtering, logs viewing, and more granular user management tools.
- **Advanced Anti-Cheat**: Move game logic validation to server-side (e.g., validate replay steps instead of just final score).
