# Krikbuzz Live — System Architecture

## 1. High-Level System Architecture

```mermaid
flowchart TD
    Client["React 19 + Vite PWA (Vercel)"]
    SW["Service Worker + localStorage Cache"]
    REST["Spring Boot REST Controllers"]
    Sec["SecurityConfig + JwtAuthenticationFilter"]
    WS["MatchWebSocketHandler (/ws/matches/{matchId})"]
    Sim["MatchSimulatorService (@Scheduled 3s)"]
    Score["ScoringService (ReentrantLock + findAndModify)"]
    Pred["PredictionService + LeaderboardService"]
    Chat["ChatService (Rate Limit + AI Moderation)"]
    AI["LiveCommentaryService / InningsSummaryService / MatchAiService"]
    LLM["HttpLlmClient (Gemini / OpenAI-compatible)"]
    DB["MongoDB (krikbuzz)"]

    Client --> SW
    Client -- "HTTPS REST + JWT" --> Sec
    Sec --> REST
    Client -- "WSS ?lastSeq=N" --> WS
    REST --> Score
    REST --> Pred
    REST --> Chat
    REST --> AI
    Sim -- "Every 3s (demo match)" --> Score
    Score -- "1. Persist Ball & Match" --> DB
    Score -- "2. Publish MatchUpdateEvent" --> WS
    Score -- "3. Evaluate Predictions" --> Pred
    Score -- "4. @Async Commentary & Summary" --> AI
    Pred --> DB
    Chat --> DB
    Chat -- "Publish CHAT_MESSAGE" --> WS
    Chat -- "Moderation check" --> LLM
    AI --> DB
    AI -- "Publish COMMENTARY_UPDATE / INNINGS_SUMMARY_UPDATE" --> WS
    AI --> LLM
```

---

## 2. Real-Time Data & Reconnect Replay Flow

```mermaid
sequenceDiagram
    participant Sim as MatchSimulatorService / Admin
    participant Score as ScoringService
    participant DB as MongoDB
    participant WS as MatchWebSocketHandler
    participant AI as LiveCommentaryService (@Async)
    participant Client as React Client (matchSocket.ts)

    Sim->>Score: recordDelivery(matchId, request)
    Score->>DB: save(Ball with next sequenceNumber)
    Score->>DB: findAndModify(Match where status not in COMPLETED, CANCELLED)
    Score->>WS: publishMatchUpdate(MatchUpdateEvent)
    WS-->>Client: JSON MatchUpdateEvent
    Score--)AI: generateCommentaryAsync(updatedMatch, delivery)
    AI->>DB: save(CommentaryEntry)
    AI->>WS: publishCommentary(CommentaryWebSocketEvent)
    WS-->>Client: JSON COMMENTARY_UPDATE

    Note over Client,WS: On WebSocket disconnect & reconnect
    Client->>WS: Connect /ws/matches/{matchId}?lastSeq=42
    WS->>DB: findByMatchIdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(42)
    WS-->>Client: Replay missed MatchUpdateEvents in order (synchronized on session)
    WS-->>Client: Resume live broadcasts
```

---

## 3. MongoDB Data Model

```mermaid
erDiagram
    USERS {
        string id PK
        string username
        string email UK
        string password
        UserRole role
        int predictionPoints
        int correctPredictions
        int totalPredictions
        instant createdAt
    }

    MATCHES {
        string id PK
        string teamA
        string teamB
        string venue
        MatchType matchType
        MatchStatus status
        int teamAScore
        int teamAWickets
        double teamAOvers
        int teamBScore
        int teamBWickets
        double teamBOvers
        int currentInnings
        string currentStriker
        string currentNonStriker
        string currentBowler
        string lastCompletedOverBowler
        int targetScore
        string result
        instant predictionDeadline
        instant createdAt
    }

    BALLS {
        string id PK
        string matchId FK
        int innings
        int overNumber
        int ballNumber
        long sequenceNumber
        string batsman
        string nonStriker
        string bowler
        int runsScored
        int extras
        ExtraType extraType
        boolean isWicket
        string wicketType
        string dismissedBatsman
        instant createdAt
    }

    COMMENTARIES {
        string id PK
        string matchId FK
        string deliveryId UK
        long sequenceNumber
        int innings
        int overNumber
        int ballNumber
        string commentaryText
        boolean aiGenerated
        instant createdAt
    }

    INNINGS_SUMMARIES {
        string id PK
        string matchId FK
        int innings
        string battingTeam
        string summaryText
        list highlights
        boolean aiGenerated
        instant createdAt
    }

    CHAT_MESSAGES {
        string id PK
        string matchId FK
        string senderId FK
        string username
        string content
        instant createdAt
    }

    PREDICTIONS {
        string id PK
        string matchId FK
        string userId FK
        string username
        PredictionCategory category
        int targetInnings
        int targetOverNumber
        long targetSequenceNumber
        string predictedValue
        PredictionStatus status
        int pointsAwarded
        string actualOutcome
        boolean evaluated
        instant createdAt
        instant evaluatedAt
    }

    MATCHES ||--o{ BALLS : "has deliveries (matchId, sequenceNumber UK)"
    MATCHES ||--o{ COMMENTARIES : "has commentary"
    MATCHES ||--o{ INNINGS_SUMMARIES : "has summaries (matchId, innings UK)"
    MATCHES ||--o{ CHAT_MESSAGES : "has chat"
    MATCHES ||--o{ PREDICTIONS : "has predictions"
    USERS ||--o{ CHAT_MESSAGES : "sends"
    USERS ||--o{ PREDICTIONS : "submits (matchId, userId, category, targets UK)"
```

### Key Indexes
- `users`: unique index on `email`
- `balls`: `matchId` index + unique compound index `match_sequence_unique_idx` on `(matchId, sequenceNumber)`
- `commentaries`: unique index on `deliveryId` + compound index `match_seq_idx` on `(matchId, sequenceNumber)`
- `innings_summaries`: unique compound index `match_innings_unique_idx` on `(matchId, innings)`
- `chat_messages`: compound index `match_created_idx` on `(matchId, createdAt)`
- `predictions`: unique compound index `match_user_target_category_unique_idx` on `(matchId, userId, category, targetInnings, targetOverNumber, targetSequenceNumber)`

---

## 4. Authentication & Authorization Architecture

- **Stateless Security:** `SecurityConfig` configures `SessionCreationPolicy.STATELESS`, disables CSRF for token-based APIs, and registers `JwtAuthenticationFilter` before `UsernamePasswordAuthenticationFilter`.
- **JWT Lifecycle:** `JwtService` signs HMAC-SHA tokens containing `sub` (normalized email), `userId`, `username`, and `role` (`FAN` or `ADMIN`). Expired or invalid tokens set `AUTH_ERROR_ATTRIBUTE` and return `401 Unauthorized`.
- **Role Enforcement:**
  - `POST /api/auth/register` always assigns `UserRole.FAN` and hashes passwords with `BCryptPasswordEncoder`.
  - `ADMIN`-only routes (`/api/admin/**`, `POST /api/matches`, `PUT /api/matches/*`, `PATCH /api/matches/**`, `POST /api/matches/*/deliveries`) are protected via URL rules and `@PreAuthorize("hasRole('ADMIN')")`.
  - `POST /api/matches/{matchId}/predictions` requires `@PreAuthorize("hasRole('FAN')")`.
  - `POST /api/matches/{matchId}/chat` requires `authenticated()` and derives sender identity strictly from the JWT `Authentication` principal.
- **CORS & WebSocket Origins:** Both `SecurityConfig` and `WebSocketConfig` read `app.cors.allowed-origins` (`CORS_ALLOWED_ORIGINS`).

---

## 5. AI Integration Architecture

- **Provider Abstraction:** `LlmClient` implemented by `HttpLlmClient` (Java `java.net.http.HttpClient`), supporting Gemini `generateContent` and OpenAI-compatible `/chat/completions`.
- **Isolated API Keys:**
  - `LiveCommentaryService` and `InningsSummaryService` use `app.ai.commentary-api-key` (`AI_COMMENTARY_API_KEY`).
  - `MatchAiService` uses `app.ai.ask-api-key` (`AI_ASK_API_KEY`).
- **Non-Blocking & Grounded Execution:**
  - `LiveCommentaryService` and `InningsSummaryService` execute asynchronously via `@Async` (`AsyncConfig`) and persist deterministic fallback text if `LlmClient` fails, ensuring `ScoringService` never blocks or rolls back.
  - `MatchAiService` uses `MatchContextBuilder` to serialize actual `Match` and `Ball` records (last 12 deliveries + aggregated player stats) into `MATCH_CONTEXT` JSON, instructing the model to never invent statistics.

---

## 6. Technical Decisions & Trade-Offs

1. **Per-Match `ReentrantLock` + Atomic `findAndModify` instead of Multi-Document Transactions:**
   - Local standalone MongoDB instances do not support multi-document transactions. `ScoringService` serializes concurrent deliveries per `matchId` with `ReentrantLock`, saves `Ball`, atomically updates `Match` via `findAndModify` (`status` not in `COMPLETED`, `CANCELLED`), and compensates by deleting the saved `Ball` if the atomic update fails.
2. **Atomic Prediction Settlement:**
   - `PredictionService` transitions `evaluated: false -> true` using `mongoOperations.findAndModify` before incrementing `User.predictionPoints` and `User.correctPredictions`, preventing duplicate point awards.
3. **Single-Instance In-Memory WebSocket & Rate-Limit State:**
   - `MatchWebSocketHandler` (`sessionsByMatch`), `ChatService` rate-limiting, and `MatchAiService` rate-limiting use in-memory `ConcurrentHashMap` structures. This keeps deployment simple on a single Render container; scaling to multiple backend instances would require Redis pub/sub and a shared rate-limit store.
4. **History API Routing + PWA Offline Cache:**
   - The frontend uses `window.history.pushState` / `popstate` (with `frontend/vercel.json` SPA rewrites) and caches match/scorecard snapshots in `localStorage` + `sw.js` Cache API for offline viewing and automatic sync on `online`.
