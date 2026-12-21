# TradeWise Frontend

Next.js client for the TradeWise microservices backend.

## Stack
- Next.js (App Router) + TypeScript
- Tailwind CSS
- TanStack Query for server state, Zustand for session and UI state
- React Hook Form + Zod
- SockJS + STOMP for live prices and alerts (one shared connection, see `src/providers/realtime-provider.tsx`)

## Setup
```bash
cp .env.example .env.local   # points at the gateway on http://localhost:8000
npm install
npm run dev
```

## Scripts
- `npm run dev` – development server on port 3000
- `npm run typecheck` – TypeScript check
- `npm run build` / `npm start` – production build and server

## Pages
- `/dashboard` – portfolio value, unrealized P/L, live prices of your holdings, leaderboard preview
- `/portfolios`, `/portfolios/[id]` – portfolios, holdings with live P/L, edit and delete
- `/strategies`, `/strategies/new`, `/strategies/[id]` – rule builder, rule summary, live monitors per strategy
- `/backtest` – run a strategy on daily history; equity curve vs buy & hold and the trade log
- `/alerts` – start, pause and delete live monitors; alert history
- `/leaderboard` – platform-wide ranking

## Required backend
The frontend expects the gateway at `NEXT_PUBLIC_API_BASE_URL` (default `http://localhost:8000`). A `401` from the API
clears the stored session and sends the user back to the login page.
