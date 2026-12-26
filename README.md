# Krikbuzz Live

A full-stack real-time cricket match centre built with **React**, **TypeScript**, **Java 25**, **Spring Boot**, **Spring Security (JWT)**, **Spring WebSocket**, and **MongoDB**. The system provides ball-by-ball live scoring, WebSocket updates with `lastSeq` reconnect replay, an always-live looping demo match simulator, AI-powered live commentary, innings summaries, and grounded match Q&A, real-time moderated fan chat, multi-scope fan predictions with a live leaderboard, an Admin Dashboard, and offline-capable PWA support.

---

## 1. Project Overview

### Purpose & Problem Solved
Live cricket platforms must deliver ball-by-ball score updates to fans in real time without losing delivery ordering, duplicating points, or letting external AI latencies block live scoring. Krikbuzz Live solves these challenges by combining:
- **Per-match `ReentrantLock` serialization and atomic MongoDB `findAndModify` updates** (`ScoringService`) with unique `(matchId, sequenceNumber)` indexes so deliveries are ordered and scores never drift under concurrent updates.
- **WebSocket fan-out and `lastSeq` reconnect replay** (`MatchWebSocketHandler`, `matchSocket.ts`) so reconnecting clients receive missed deliveries in order before live updates.
- **Non-blocking `@Async` AI pipelines** (`LiveCommentaryService`, `InningsSummaryService`) with deterministic fallbacks so AI provider failures or rate limits never interrupt scoring.
- **Role-based access control (RBAC)** separating `FAN` interactive features (predictions, chat) from `ADMIN` match, scoring, and user-role management.

### Architecture & Workflow
- **Frontend (`frontend/`):** A React 19 + TypeScript + Tailwind CSS v4 Progressive Web App served by Vite (`vercel.json` SPA rewrites). It communicates with the backend via REST services (`src/services/*`) and WebSockets (`src/services/matchSocket.ts`), caches match/scorecard snapshots for offline viewing (`src/utils/offlineCache.ts`, `public/sw.js`), and supports browser wicket notifications and Voice *Ask the Match*.
- **Backend (`backend/`):** A layered Java 25 + Spring Boot 4.2.1 application organized into `config`, `controller`, `dto`, `exception`, `model`, `repository`, `security`, `service`, and `websocket` packages.
- **Database (MongoDB):** Stores `users`, `matches`, `balls`, `commentaries`, `innings_summaries`, `chat_messages`, and `predictions` documents with unique and compound indexes.

---

## 2. Features

- **User Registration & Login:** Account creation (`FAN` role enforced on `POST /api/auth/register`) and unified JWT login (`POST /api/auth/login`) for `FAN` and `ADMIN` accounts.
- **Stateless JWT Authentication & RBAC:** Bearer token authentication with `BCryptPasswordEncoder` password hashing and server-enforced `FAN` / `ADMIN` authorization (`SecurityConfig`, `@PreAuthorize`).
- **Live Match Centre & Scorecard:** Real-time scores, legal-ball overs, run rates, batting/bowling tables, extras breakdown, fall of wickets, yet-to-bat lineups, and `(C)` / `(Wk)` player markers.
- **WebSocket Realtime & `lastSeq` Replay:** Per-match WebSocket streams (`/ws/matches/{matchId}`) with exponential-backoff reconnection and missed-delivery replay via `?lastSeq=<n>` or JSON `{"lastSeq": <n>}`.
- **Always-Live Demo Match Simulator:** `MatchSimulatorService` maintains an India vs Australia T20 demo match (`id: "demo"`), recording a delivery every 3 seconds and auto-restarting after a 20-tick (~60s) post-match pause.
- **AI Commentary, Innings Summaries & Ask the Match:**
  - `LiveCommentaryService`: Asynchronous per-ball commentary using `AI_COMMENTARY_API_KEY` with fallback text.
  - `InningsSummaryService`: 3-highlight innings summaries generated automatically when an innings ends.
  - `MatchAiService`: Grounded match Q&A (`POST /api/matches/{matchId}/ask`) using `AI_ASK_API_KEY`, rate-limited (5 questions / 30s), with browser speech-to-text and text-to-speech.
- **Fan Chat & AI Moderation:** Real-time WebSocket chat with rate limiting (5 messages / 10 seconds), 5-second duplicate cooldown, and rule/AI moderation returning HTTP `422`.
- **Fan Predictions & Leaderboards:** Match Winner, Top Batsman, Highest Wicket-Taker, Total Match Runs, Next-Ball, Next-Over, and Innings predictions with deadline/start locking, atomic `findAndModify` settlement, and paginated Global/Match leaderboards.
- **Admin Dashboard:** Overview metrics, match creation/editing/start/cancel controls, and user role management with primary-admin and last-admin protection.
- **Offline PWA & Wicket Push Notifications:** Installable PWA (`manifest.webmanifest`, `sw.js`), offline scorecard cache with auto-sync on reconnect, and per-match opt-in browser wicket alerts.

---

## 3. Technology Stack

| Layer | Technologies |
| :--- | :--- |
| **Frontend** | React 19, TypeScript ~5.8, Vite 6, Tailwind CSS 4 (`@tailwindcss/vite`), Lucide React, Web Speech & Notification APIs, Service Worker |
| **Backend** | Java 25, Spring Boot 4.2.1, Spring Data MongoDB, Spring Security, Spring WebSocket, Spring Validation, Maven Wrapper |
| **Database** | MongoDB (Local `mongodb://localhost:27017` or MongoDB Atlas) |
| **Authentication** | Stateless JWT (`io.jsonwebtoken` / JJWT) and `BCryptPasswordEncoder` |
| **AI Provider** | Google Gemini API (`v1beta`, default `gemini-3.5-flash-lite`) or OpenAI-compatible API via `HttpLlmClient` |
| **Testing** | JUnit 5, Mockito, Spring Boot Test (`MockMvc`), `StandardWebSocketClient`, `tsc -b && vite build` |
| **Deployment** | Vercel (Frontend), Render Docker (`eclipse-temurin:25`, Backend), MongoDB Atlas (Database) |

---

## 4. Project Structure

```text
Krikbuzz-Live/
├── README.md
├── ARCHITECTURE.md
├── backend/
│   ├── .env                          # Local backend secrets (gitignored)
│   ├── .env.example                  # Backend environment variable template
│   ├── Dockerfile                    # Multi-stage Java 25 Docker build for Render
│   ├── mvnw / mvnw.cmd               # Maven Wrapper
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/krikbuzz/backend/
│       │   │   ├── config/           # AsyncConfig, PredictionPointsProperties, SecurityConfig, WebSocketConfig
│       │   │   ├── controller/       # Admin, Auth, Chat, Commentary, Delivery, Health, InningsSummary, Leaderboard, MatchAi, Match, Prediction
│       │   │   ├── dto/              # Request, Response, and WebSocket event records
│       │   │   ├── exception/        # Domain exceptions (422 ChatModerationException, etc.) & GlobalExceptionHandler
│       │   │   ├── model/            # MongoDB documents & enums (User, Match, Ball, CommentaryEntry, InningsSummary, ChatMessage, Prediction)
│       │   │   ├── repository/       # Spring Data MongoDB repositories
│       │   │   ├── security/         # JwtService, JwtAuthenticationFilter, CustomUserDetailsService
│       │   │   ├── service/          # ScoringService, MatchSimulatorService, PredictionService, LeaderboardService, ChatService, AI services
│       │   │   └── websocket/        # MatchUpdatePublisher & MatchWebSocketHandler
│       │   └── resources/
│       │       └── application.properties
│       └── test/
│           └── java/com/krikbuzz/backend/ # 115 unit and integration tests
└── frontend/
    ├── .env                          # Local frontend environment variables (gitignored)
    ├── .env.example                  # Frontend environment variable template
    ├── index.html
    ├── package.json
    ├── tsconfig.json
    ├── vercel.json                   # Vercel SPA route rewrites
    ├── vite.config.ts
    ├── public/
    │   ├── icon.svg
    │   ├── manifest.webmanifest
    │   └── sw.js                     # Offline PWA service worker
    └── src/
        ├── App.tsx                   # History API routing, WebSocket orchestration, offline sync
        ├── main.tsx                  # Service worker registration & AuthProvider root
        ├── components/               # HomePage, Navbar, MatchCard, MatchDetailsModal, AdminDashboard, AskMatchPanel, FanChat, PredictionsPanel, LeaderboardPage, Auth pages
        ├── context/                  # AuthContext
        ├── services/                 # matchApi, authApi, adminApi, chatApi, commentaryApi, summaryApi, aiApi, predictionApi, matchSocket
        ├── types/                    # TypeScript domain interfaces
        └── utils/                    # matchStats, offlineCache, wicketNotifications
```

---

## 5. Prerequisites

Ensure the following tools are installed on your machine:
- **Java:** JDK 25 (`java -version`)
- **Node.js:** `v20+` LTS and `npm`
- **MongoDB:** Running locally on `mongodb://localhost:27017` (or a MongoDB Atlas URI)
- **Git**

---

## 6. Installation and Setup (Windows PowerShell)

### 1. Clone the Repository
```powershell
git clone https://github.com/Rutwik8610/krikbuzz-live.git
cd krikbuzz-live
```

### 2. Configure Backend Environment Variables
```powershell
cd backend
Copy-Item .env.example .env
```
Contents of `backend\.env.example`:
```properties
# Example environment variables for local development
# Set MONGODB_URI in your shell or environment; never commit real credentials.
MONGODB_URI=mongodb://localhost:27017
MONGODB_DATABASE=krikbuzz
JWT_SECRET=replace-with-a-strong-256-bit-secret
JWT_EXPIRATION_MS=86400000
AI_PROVIDER=gemini
AI_COMMENTARY_API_KEY=
AI_ASK_API_KEY=
AI_MODEL=gemini-3.5-flash-lite
```
*(Edit `backend\.env` with your own Gemini API keys and a strong `JWT_SECRET` for local development. Never commit `.env`.)*

### 3. Configure Frontend Environment Variables & Install Dependencies
```powershell
cd ..\frontend
Copy-Item .env.example .env
npm install
cd ..
```
Contents of `frontend\.env.example`:
```properties
# Backend API base URL
VITE_API_BASE_URL=http://localhost:8080
```

### 4. Test Accounts & Admin Setup
There are **no hardcoded or seeded login credentials** in the codebase. Public registration (`POST /api/auth/register`) always assigns `UserRole.FAN`.

1. Register a `FAN` account via the **Register** page in the UI (or `POST /api/auth/register`).
2. To create your first `ADMIN` account, promote that registered user in MongoDB (`krikbuzz` database):
   ```javascript
   use krikbuzz
   db.users.updateOne(
     { email: "your-email@example.com" },
     { $set: { role: "ADMIN" } }
   )
   ```
3. Log out and log back in so a fresh JWT with `ADMIN` role is issued. Subsequent users can be promoted/demoted from **Admin Dashboard → Users** (the earliest `ADMIN` is protected as the permanent primary admin).

---

## 7. Running the Application

Start MongoDB locally (`localhost:27017`), then start the backend and frontend in **two separate PowerShell terminals** from the project root.

**Terminal 1 — Backend API (`http://localhost:8080`):**
```powershell
cd backend
.\mvnw.cmd spring-boot:run
```
Verify the backend health check in PowerShell:
```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/health" -Method Get
```
Expected response:
```json
{
  "status": "UP",
  "database": "krikbuzz",
  "timestamp": "..."
}
```

**Terminal 2 — Frontend App (`http://localhost:5173`):**
```powershell
cd frontend
npm run dev
```
Open `http://localhost:5173` in your browser.

---

## 8. User Roles

| Role | Capabilities |
| :--- | :--- |
| **`FAN`** | Register and log in, view live/upcoming/completed matches, follow WebSocket scorecards and AI commentary, post moderated fan chat messages, ask the AI Match Assistant, and submit match/innings/over/ball predictions to climb the leaderboard. |
| **`ADMIN`** | View Admin Dashboard metrics, create/edit/start/cancel matches, record ball-by-ball deliveries, and manage user roles (with primary-admin and last-admin protection). |

- **Unified Login:** Both `FAN` and `ADMIN` accounts sign in through `/login` (`POST /api/auth/login`).
- **Privilege Protection:** `POST /api/auth/register` enforces `UserRole.FAN`, and `SecurityConfig` + `@PreAuthorize` enforce `ADMIN` and `FAN` permissions on the server.

---

## 9. API Documentation

Base URL (local): `http://localhost:8080`

| Method | Endpoint | Auth Required | Required Role | Description |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/api/health` | No | Public | Verifies API and MongoDB connectivity (`ping: 1`). |
| `POST` | `/api/auth/register` | No | Public | Registers a new `FAN` account (`201 Created`) with BCrypt password hashing. |
| `POST` | `/api/auth/login` | No | Public | Authenticates email & password, returns signed JWT and user summary. |
| `GET` | `/api/auth/me` | Yes (Bearer JWT) | Any authenticated | Returns current authenticated user profile. |
| `GET` | `/api/matches` | No | Public | Lists all matches ordered newest first. |
| `GET` | `/api/matches/{id}` | No | Public | Returns a single match by ID (`404` if not found). |
| `GET` | `/api/matches/status/{status}` | No | Public | Filters matches by `UPCOMING`, `LIVE`, `COMPLETED`, or `CANCELLED`. |
| `POST` | `/api/matches` | Yes (Bearer JWT) | `ADMIN` | Creates a new match. |
| `PUT` | `/api/matches/{id}` | Yes (Bearer JWT) | `ADMIN` | Updates an `UPCOMING` match. |
| `PATCH` | `/api/matches/{id}/start` | Yes (Bearer JWT) | `ADMIN` | Transitions an `UPCOMING` match to `LIVE`. |
| `PATCH` | `/api/matches/{id}/cancel` | Yes (Bearer JWT) | `ADMIN` | Cancels an `UPCOMING` match and voids pending predictions. |
| `POST` | `/api/matches/{matchId}/deliveries` | Yes (Bearer JWT) | `ADMIN` | Records a ball-by-ball delivery, updates score/lifecycle atomically, and triggers AI commentary. |
| `GET` | `/api/matches/{matchId}/deliveries` | No | Public | Retrieves all deliveries for a match ordered by `sequenceNumber`. |
| `GET` | `/api/matches/{matchId}/innings/{innings}/deliveries` | No | Public | Retrieves deliveries for a specific innings (`1–4`). |
| `GET` | `/api/matches/{matchId}/commentary` | No | Public | Retrieves persisted live commentary in sequence order. |
| `GET` | `/api/matches/{matchId}/summaries` | No | Public | Retrieves AI innings summaries (with 3 highlights) ordered by innings. |
| `POST` | `/api/matches/{matchId}/ask` | No (Rate-limited: 5 / 30s) | Public | Answers match questions strictly from persisted MongoDB match & ball data. |
| `GET` | `/api/matches/{matchId}/chat` | No | Public | Retrieves up to 100 recent fan chat messages. |
| `POST` | `/api/matches/{matchId}/chat` | Yes (Bearer JWT) | Any authenticated | Posts a rate-limited (5 / 10s), moderated chat message (`422` if blocked). |
| `GET` | `/api/matches/{matchId}/predictions/options` | No | Public | Returns teams, resolved players, live targets, lock status, and point config. |
| `POST` | `/api/matches/{matchId}/predictions` | Yes (Bearer JWT) | `FAN` | Submits a match, innings, next-over, or next-ball prediction (`201 Created`). |
| `GET` | `/api/matches/{matchId}/predictions/me` | Yes (Bearer JWT) | Any authenticated | Retrieves the authenticated user's predictions for a match. |
| `GET` | `/api/leaderboard` | No | Public | Paginated global fan prediction leaderboard (`page`, `size`). |
| `GET` | `/api/matches/{matchId}/leaderboard` | No | Public | Paginated match-specific fan prediction leaderboard (`page`, `size`). |
| `GET` | `/api/admin/overview` | Yes (Bearer JWT) | `ADMIN` | Returns match counts, user count, and 5 most recent matches. |
| `GET` | `/api/admin/users` | Yes (Bearer JWT) | `ADMIN` | Lists all registered users (excludes password hashes). |
| `PATCH` | `/api/admin/users/{id}/role` | Yes (Bearer JWT) | `ADMIN` | Updates a user's role (protects primary admin and last admin). |

**WebSocket Endpoint:** `/ws/matches/{matchId}` (optional `?lastSeq=<n>` query param or `{"lastSeq": <n>}` text message for missed-delivery replay). Broadcasts `MatchUpdateEvent`, `CHAT_MESSAGE`, `COMMENTARY_UPDATE`, and `INNINGS_SUMMARY_UPDATE`.

---

## 10. Testing & Deployment

### Backend Unit & Integration Tests
```powershell
cd backend
.\mvnw.cmd test
```
Runs **115 unit and integration tests** (requires local MongoDB on `localhost:27017`), covering:
- Registration, login, JWT expiration/validation, and `FAN` vs `ADMIN` authorization.
- Match CRUD, lifecycle transitions, strike/bowler rotation, extras, wickets, and atomic scoring.
- `MatchSimulatorService` 3-second delivery generation and 20-tick post-match auto-looping.
- WebSocket fan-out (including a **50-concurrent-client benchmark** verified at `617 ms` / `< 1000 ms`), `lastSeq` reconnect replay, and chat broadcasting.
- Fan Chat rate limiting (5 msgs / 10s), duplicate cooldown, and AI moderation (`422`).
- AI commentary, 3-highlight innings summaries, Ask the Match grounding, and provider-failure fallbacks.
- All prediction categories, locking, atomic settlement, and paginated leaderboards.

### Frontend TypeScript Check & Production Build
```powershell
cd frontend
npm run build
```

### Hosted Production Deployment
- **Live Frontend (Vercel):** https://krikbuzz-live-virid-three.vercel.app
  - Root directory `frontend`, build command `npm run build`, output `dist`, SPA rewrite in `frontend/vercel.json`, environment variable `VITE_API_BASE_URL=<render-backend-url>`.
- **Backend (Render):** Docker runtime using `backend/Dockerfile` (`eclipse-temurin:25`), health check `/api/health`, environment variables `MONGODB_URI`, `MONGODB_DATABASE=krikbuzz`, `CORS_ALLOWED_ORIGINS=https://krikbuzz-live-virid-three.vercel.app`, `JWT_SECRET`, `AI_COMMENTARY_API_KEY`, `AI_ASK_API_KEY`, `SIMULATOR_ENABLED=true`.
- **Database (MongoDB Atlas):** M0 cluster with database user and network access configured for Render.

---

## 11. My AI Usage

- **AI Services Implemented in Krikbuzz Live:**
  - `HttpLlmClient` (`LlmClient`) integrates with Google Gemini (`v1beta`, default `gemini-3.5-flash-lite`) or OpenAI-compatible endpoints (`AI_PROVIDER`, `AI_BASE_URL`, `AI_TIMEOUT_MS=10000`).
  - **Key Isolation:** `AI_COMMENTARY_API_KEY` powers `LiveCommentaryService` and `InningsSummaryService`; `AI_ASK_API_KEY` powers `MatchAiService`.
  - **Token & Reliability Management:** Responses cap output at `maxOutputTokens: 300` (`temperature: 0.2`); `MatchContextBuilder` bounds prompt context to aggregated player stats + the last 12 deliveries; `MatchAiService` rate-limits callers to 5 questions / 30s (`429`); `@Async` commentary/summaries fall back to deterministic templates if the provider fails.
- **AI Coding Assistants:** Used during development for requirements breakdown, scaffolding, debugging (Spring Boot 4 / MongoDB / Gemini API integration), test generation, and documentation formatting, with all logic and tests verified by the developer.

---

## 12. Future Enhancements

- Multi-instance WebSocket scaling with Redis pub/sub and a distributed rate-limit store.
- Automated frontend unit and end-to-end test suite (Vitest / Playwright).
- Dedicated CI/CD workflow running `.\mvnw.cmd test` and `npm run build` on pull requests.

---

## 13. Repository

- **GitHub:** [https://github.com/Rutwik8610/krikbuzz-live](https://github.com/Rutwik8610/krikbuzz-live)

---

## 14. Examiner / Evaluator Admin Access

For project evaluation, an `ADMIN` account is available on the hosted deployment to test the Admin Dashboard (match creation/management and user role management):

- **Email (Login):** `admin99@gmail.com`
- **Password:** `admin4543`

> **Note:** These credentials are **temporary and provided solely for examination/evaluation purposes**. Do not use them in production environments.
