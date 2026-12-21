# TradeWise
**Distributed Algorithmic Trading Simulation Platform**

A production-style fintech system built using microservices, event-driven architecture, and real-time data pipelines.

---

## Why This Project Exists

TradeWise is not just a CRUD application.

It is a system design-focused platform that simulates how real-world trading systems handle:

- Distributed services
- Real-time market data
- Asynchronous messaging
- Strategy execution engines
- Portfolio analytics

---

## Demo

Watch full system demo:

https://github.com/user-attachments/assets/5c8b6113-e8f8-4f10-8def-987a19e0bd1f

Demo covers:
- Full system startup (Docker → all services)
- Authentication flow (JWT)
- Portfolio creation & asset management
- Strategy creation (RSI-based rules)
- Backtesting execution
- Leaderboard ranking
- Realtime updates (Kafka + WebSocket)

---

## Architecture

### Interactive Diagram (Best for Desktop)

```mermaid
flowchart TB
    %% =========================
    %% CLIENT
    %% =========================
    subgraph CLIENT["Client Layer"]
        U[User]
        FE[Frontend Dashboard<br/>Next.js + TypeScript]
        U --> FE
    end

    %% =========================
    %% GATEWAY
    %% =========================
    subgraph GATEWAY["Gateway Layer"]
        GW[API Gateway<br/>Spring Cloud Gateway<br/>JWT Authentication + Routing]
    end

    FE --> GW

    %% =========================
    %% CORE SERVICES
    %% =========================
    subgraph SERVICES["Core Microservices"]
        US[User Service<br/>Auth + User Info]
        PS[Portfolio Service<br/>Portfolios + Assets]
        SS[Strategy Service<br/>Strategies + Rules]
        BS[Backtesting Service<br/>ta4j Simulation Engine]
        MDS[Market Data Service<br/>Live + Historical Prices]
        LS[Leaderboard Service<br/>Portfolio Ranking]
        NS[Notification Service<br/>Kafka Consumer + WebSocket Push]
    end

    %% =========================
    %% STORAGE
    %% =========================
    subgraph STORAGE["Data Layer"]
        UDB[(User DB)]
        PDB[(Portfolio DB)]
        SDB[(Strategy DB)]
        NDB[(Notification DB)]
    end

    %% =========================
    %% STREAMING
    %% =========================
    subgraph STREAMING["Messaging Layer"]
        K[(Apache Kafka)]
    end

    %% =========================
    %% EXTERNAL
    %% =========================
    subgraph EXTERNAL["External Providers"]
        FH[Finnhub]
        AV[AlphaVantage]
    end

    %% Gateway routes
    GW --> US
    GW --> PS
    GW --> SS
    GW --> BS
    GW --> LS
    GW --> NS
    GW --> MDS

    %% DB ownership
    US --> UDB
    PS --> PDB
    SS --> SDB
    NS --> NDB

    %% Internal sync calls
    BS --> SS
    BS --> MDS
    LS --> PS
    LS --> MDS
    US --> PS
    US --> SS

    %% External ingestion
    FH --> MDS
    AV --> MDS

    %% Async realtime path
    MDS --> K
    K --> NS
    NS --> FE
```

### Static Diagram (Mobile Friendly)

<img width="3486" height="2434" alt="mermaid-diagram" src="https://github.com/user-attachments/assets/f87480f5-f77c-41d0-a036-1e9256e0868f" />


---

## Service Breakdown

Each service is independently deployable, owns its data, and communicates via REST or Kafka.

| Service              | Port | Role            | Key Responsibility                              |
|----------------------|------|-----------------|-------------------------------------------------|
| API Gateway          | 8000 | Entry Layer     | JWT auth, routing, request filtering            |
| User Service         | 8081 | Identity        | Authentication, user info, dashboard aggregation|
| Portfolio Service    | 8082 | Core Domain     | Portfolio & asset lifecycle                     |
| Strategy Service     | 8083 | Core Domain     | Rule-based trading strategies                   |
| Market Data Service  | 8084 | Data Ingestion  | Live + historical market data                   |
| Backtesting Service  | 8085 | Compute         | Strategy simulation engine (ta4j)               |
| Notification Service | 8086 | Event Consumer  | Kafka → WebSocket delivery                      |
| Leaderboard Service  | 8087 | Aggregation     | Portfolio ranking + caching                     |

Only the gateway (8000), PostgreSQL (5433) and Kafka (9092) are published on the host. The other services are
reachable only inside the Docker network: they trust the `X-User-Email` header that the gateway sets after
validating the JWT, so exposing them directly would let anyone impersonate a user. The gateway also strips any
client-supplied `X-User-Email` header and returns 404 for `/internal` service-to-service endpoints.

---

## Core System Flows

### 1. Authentication Flow
- User registers & logs in via API Gateway
- JWT issued and validated centrally
- Identity propagated via headers

### 2. Portfolio Flow
- Create portfolio
- Add assets (e.g., IBM)
- Ownership enforced per user

### 3. Strategy Flow
- Define BUY / SELL rule groups
- Indicators supported:
  - PRICE
  - SMA
  - EMA
  - RSI

### 4. Backtesting Flow
- Fetch strategy from Strategy Service
- Fetch daily history from Market Data Service (cached; falls back to the free "compact" range)
- Simulate with ta4j indicators: long-only, all-in with the available cash, fills at the close,
  no signals during the indicator warm-up period, open position closed on the last day

Returns:
- Final equity, profit/loss and return %
- Buy & hold return for comparison
- Trades (won/lost), win rate, max drawdown, time in market
- Equity curve and the full trade log

### 5. Realtime Flow
- Finnhub → Market Data Service (live trades, reconnects with back-off)
- Published to Kafka (`price-updates`)
- Notification Service streams prices to `/topic/prices/{SYMBOL}` over STOMP/SockJS

### 6. Live Strategy Alerts
- A user starts a *monitor*: one of their strategies on one symbol
- Live trades are aggregated into one-minute bars; once enough bars exist for the indicators, the BUY and SELL
  rules are evaluated on every bar
- When a rule turns from false to true an alert is stored and pushed to the user's private queue
  (`/user/queue/notifications`), with a cooldown to avoid repeats

### 7. Leaderboard Flow
- Fetch portfolios + assets
- Fetch current prices in one batch call
- Compute unrealized returns on priced holdings
- Rank portfolios (owner emails masked)
- Refresh every minute, keeping the last good ranking if a refresh fails

---

## Tech Stack

### Backend
- Java 17
- Spring Boot 3
- Spring Security
- Spring Cloud Gateway
- Apache Kafka
- PostgreSQL
- ta4j
- WebSocket / STOMP
- Docker / Docker Compose

### Frontend
- Next.js
- TypeScript
- Tailwind CSS
- TanStack Query
- Zustand
- React Hook Form + Zod
- SockJS + STOMP

---

## Running the Project

### Prerequisites
- Docker Desktop
- Node.js 20+
- npm

### Configure
```bash
cd tradewise
cp .env.example .env
```
Edit `.env`:

| Variable               | Purpose |
|------------------------|---------|
| `JWT_SECRET`           | HMAC key for JWTs, at least 32 characters. Change it for anything but local use. |
| `POSTGRES_*`           | Database credentials. |
| `FINNHUB_API_KEY`      | Free key from finnhub.io for live prices. Without it the app works, but nothing streams and live alerts never fire. |
| `ALPHAVANTAGE_API_KEY` | Free key from alphavantage.co for quotes and history. The default `demo` key only serves IBM. The free tier allows 25 requests a day, which TradeWise caches. |
| `ALLOWED_ORIGINS`      | Comma-separated origins allowed by CORS (default `http://localhost:3000`). |

### Start Backend
```bash
cd tradewise
docker compose up --build -d      # or ./start.sh
```

### Start Frontend
```bash
cd tradewise/frontend/tradewise-client
cp .env.example .env.local
npm install
npm run dev
```

### Access
- Frontend: http://localhost:3000
- API Gateway: http://localhost:8000

### Run the Tests
```bash
cd tradewise/backend/<service>
mvn test                           # each service has its own suite (H2, no Docker needed)

cd tradewise/frontend/tradewise-client
npm run typecheck && npm run build
```

---

## API Overview

All endpoints go through the gateway and, apart from `/api/auth/**`, need `Authorization: Bearer <token>`.

| Area          | Endpoints |
|---------------|-----------|
| Auth          | `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/users/me` |
| Dashboard     | `GET /api/dashboard/analytics` |
| Portfolios    | `GET/POST /api/portfolios`, `GET/PUT/DELETE /api/portfolios/{id}`, `GET /api/portfolios/assets`, `GET/POST /api/portfolios/{id}/assets`, `DELETE /api/portfolios/{id}/assets/{assetId}` |
| Strategies    | `GET/POST /api/strategies`, `GET/DELETE /api/strategies/{id}` |
| Backtest      | `POST /api/backtest` |
| Market data   | `GET /api/market-data/{symbol}`, `GET /api/market-data/prices?symbols=A,B`, `GET /api/market-data/history?symbol=&startDate=&endDate=` |
| Alerts        | `GET /api/notifications`, `GET /api/notifications/summary`, `PATCH /api/notifications/{id}/read`, `POST /api/notifications/read-all`, `DELETE /api/notifications/{id}` |
| Monitors      | `GET/POST /api/notifications/monitors`, `PATCH/DELETE /api/notifications/monitors/{id}` |
| Leaderboard   | `GET /api/leaderboard` |
| Realtime      | SockJS `/ws?token=<jwt>`; subscribe to `/topic/prices/{SYMBOL}` and `/user/queue/notifications` |

---

## Smoke Test Flow

1. Register
2. Login
3. `/api/users/me`
4. Create portfolio
5. Add asset
6. Create strategy
7. Run backtest (IBM works with the demo key)
8. Start a live monitor on the Live alerts page
9. Check leaderboard
10. Observe realtime prices and alerts (needs a Finnhub key and an open market)

---

## What Makes This Project Strong

This project demonstrates:

- Microservices architecture
- Gateway-based authentication
- Event-driven systems (Kafka)
- Realtime streaming (WebSockets)
- Distributed system design
- Fintech-style workflows

---

## Challenges Solved

- Strategy to Backtesting contract mismatch
- Inter-service communication design
- Leaderboard consistency & caching
- Docker orchestration
- Real-time data synchronization

---

## Future Improvements

- Distributed tracing (Zipkin / Jaeger)
- Centralized logging
- Kubernetes deployment
- Broker API integration
- Advanced analytics dashboards

---

## Key Learnings

- Designing loosely coupled systems
- Handling async vs sync flows
- Building resilient distributed systems
- Thinking in terms of service boundaries

---

## Note

TradeWise is built as a system design-first project, not just a feature-driven app. It reflects how real-world fintech systems are structured and scaled.

---

*Developed by Utkarsh Alshi*
