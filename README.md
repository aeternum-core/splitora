<div align="center">

<img src="./assets/splitora-hero.svg" alt="Splitora — Spend Together. Settle Smarter." width="100%" />

<br />
<br />

[![Live App (Vercel)](https://img.shields.io/badge/Live_App-Vercel-0B132B?style=for-the-badge&logo=vercel&logoColor=22D3EE)](https://splitora-psi.vercel.app)
[![Backend API (Railway)](https://img.shields.io/badge/API-Railway-0B132B?style=for-the-badge&logo=railway&logoColor=34D399)](https://splitora-backend-production.up.railway.app/swagger-ui.html)
[![Java 21](https://img.shields.io/badge/Java-21-0B132B?style=for-the-badge&logo=openjdk&logoColor=818CF8)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot 3.4.1](https://img.shields.io/badge/Spring_Boot-3.4.1-0B132B?style=for-the-badge&logo=springboot&logoColor=34D399)](https://spring.io/projects/spring-boot)
[![React 18 + TypeScript](https://img.shields.io/badge/React_18-TypeScript-0B132B?style=for-the-badge&logo=react&logoColor=22D3EE)](https://react.dev/)
[![PostgreSQL 17 (Supabase)](https://img.shields.io/badge/Supabase-PostgreSQL-0B132B?style=for-the-badge&logo=postgresql&logoColor=34D399)](https://supabase.com/)

<h3>Splitora — Spend Together. Settle Smarter.</h3>
<p><em>Digital Wallet and Expense Sharing System</em></p>

</div>

---

### Built Under Team

> **Developed by:** **Likith V** · **Ajay Raam B** · **Roshni M** · **Dattasri Gowda**  
> **Academic Project Title:** Digital Wallet and Expense Sharing System  
> **Academic Context:** B.E. 3rd Semester — Artificial Intelligence & Data Science, Java OOP Micro-Project

Splitora is a full-stack digital wallet and group expense-sharing platform built with **React + TypeScript**, **Java 21 + Spring Boot 3**, and **PostgreSQL + Flyway**.

> [!NOTE]
> **Academic Simulation Notice:** Wallet funding in Splitora is simulated for academic demonstration. Splitora does not connect to real banks, payment gateways, or transfer actual funds. All money movement (wallet top-ups, peer transfers, and settlement confirmations) is clearly badged as **Test Mode — Simulated Funds**, while persisting real atomic `@Transactional` `BigDecimal` ledger records to PostgreSQL.

<img src="./assets/gradient-divider.svg" alt="" width="100%" />

## Live Cloud Deployment

| Service | Platform | Live Endpoint |
|---|---|---|
| **Web Frontend (Primary)** | Vercel | [splitora-psi.vercel.app](https://splitora-psi.vercel.app) |
| **Web Frontend (Mirror)** | Railway | [splitora-frontend-production.up.railway.app](https://splitora-frontend-production.up.railway.app) |
| **REST API** | Railway | `https://splitora-backend-production.up.railway.app/api` |
| **OpenAPI / Swagger UI** | Railway | [splitora-backend-production.up.railway.app/swagger-ui.html](https://splitora-backend-production.up.railway.app/swagger-ui.html) |
| **Health Endpoint** | Railway | [splitora-backend-production.up.railway.app/actuator/health](https://splitora-backend-production.up.railway.app/actuator/health) |
| **Managed Database** | Supabase | PostgreSQL 17.12 (`ap-south-1` Session Pooler, Port `5432`) |

<img src="./assets/gradient-divider.svg" alt="" width="100%" />

## Architecture Overview

```text
React + TypeScript (Vite + Tailwind + Recharts)
        │  REST / JSON + JWT Bearer Auth
        ▼
Java 21 Spring Boot 3.4.1 REST API (com.splitora)
        │  Spring Data JPA + Hibernate + Flyway
        ▼
PostgreSQL 16 Relational Database (Local / Supabase PostgreSQL 17)
```

<img src="./assets/gradient-divider.svg" alt="" width="100%" />

## Project Directory Structure

```text
splitora/
├── .env.example
├── docker-compose.yml
├── README.md
├── assets/
│   ├── splitora-hero.svg
│   └── gradient-divider.svg
├── backend/
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/splitora/
│       │   │   ├── SplitoraApplication.java
│       │   │   ├── algorithm/       # DebtCalculatorService, ExactMinCashFlowSimplifier, GreedyDebtSimplifier
│       │   │   ├── config/          # SecurityConfig, OpenApiConfig
│       │   │   ├── controller/      # REST controllers
│       │   │   ├── domain/          # AbstractLedgerOperation + concrete subclasses
│       │   │   ├── dto/             # Validated request/response Java records
│       │   │   ├── entity/          # JPA entities + enums + BaseAuditEntity
│       │   │   ├── exception/       # Custom exceptions + GlobalExceptionHandler
│       │   │   ├── repository/      # Spring Data JPA repositories & pessimistic locks
│       │   │   ├── security/        # JwtService, JwtAuthenticationFilter, CustomUserDetails
│       │   │   └── service/         # Business logic + SplitStrategy implementations
│       │   └── resources/
│       │       ├── application.yml
│       │       └── db/migration/
│       │           ├── V1__initial_schema.sql
│       │           └── V2__enable_rls_security.sql
│       └── test/
│           ├── java/com/splitora/
│           └── resources/application-test.yml
└── frontend/
    ├── package.json
    ├── vite.config.ts
    └── src/
        ├── components/      # BrandLogo, Avatar, Modal, ExpenseFormModal, SettlementModal, ProtectedRoute
        ├── context/         # AuthContext, ThemeContext, ToastContext
        ├── layouts/         # AppLayout (responsive sidebar + topbar + notifications + profile menu)
        ├── pages/           # Dashboard, Wallet, SendMoney, Groups, GroupDetail, SharedExpenses, Settlements, Transactions, Analytics, Profile, Settings, Login, Register
        ├── services/        # Axios client + typed API modules
        ├── test/            # Vitest + React Testing Library integration tests
        ├── types/           # TypeScript domain models
        └── utils/           # INR currency & date formatters
```

<img src="./assets/gradient-divider.svg" alt="" width="100%" />

## Java OOP Concepts Demonstrated

1. **Abstraction & Inheritance (`BaseAuditEntity`, `AbstractLedgerOperation`):**
   - `BaseAuditEntity` (`@MappedSuperclass`) extracts shared audit timestamps (`createdAt`, `updatedAt`) and lifecycle hooks (`@PrePersist`, `@PreUpdate`) inherited by persistent entities.
   - `AbstractLedgerOperation` defines the template workflow (`createLedgerEntry`) for financial ledger operations while declaring abstract hooks (`getTransactionType`, `validateOperationRules`, `buildDescription`).
2. **Polymorphism & Method Overriding (`WalletFundingOperation`, `PeerTransferOperation`, `SharedExpenseOperation`, `SettlementPaymentOperation`):**
   - Concrete subclasses override validation rules and ledger descriptions cleanly.
3. **Interfaces & Strategy Pattern (`SplitStrategy`, `SplitStrategyFactory`):**
   - `SplitStrategy` defines a common contract implemented by `EqualSplitStrategy`, `ExactSplitStrategy`, and `PercentageSplitStrategy`. `SplitStrategyFactory` resolves the strategy dynamically using a `Map<SplitMethod, SplitStrategy>`.
4. **Algorithmic Polymorphism (`DebtSimplificationAlgorithm`):**
   - Implemented by `ExactMinCashFlowSimplifier` (exact bitmask DP with memoization for `<= 12` non-zero balances) and `GreedyDebtSimplifier` (`O(n log n)` max-heap matching for larger groups).
5. **Encapsulation (`Wallet`):**
   - Protects balance invariants via `credit(BigDecimal)` and `debit(BigDecimal)` domain methods, enforcing `BigDecimal` 2-decimal INR scale and preventing negative balances without exposing raw balance setters.
6. **Exception Handling & Collections:**
   - Custom exception hierarchy (`SplitoraException`) handled centrally by `GlobalExceptionHandler`, alongside `PriorityQueue`, `EnumMap`, `LinkedHashMap`, and `List` streams.

<img src="./assets/gradient-divider.svg" alt="" width="100%" />

## Database Schema Overview

Managed via Flyway (`V1__initial_schema.sql` and `V2__enable_rls_security.sql`):

| Table | Responsibility |
|---|---|
| `users` | User accounts, BCrypt password hashes, status, avatar color, currency preference. |
| `wallets` | 1-to-1 wallet per user, `NUMERIC(19,2)` balance with `CHECK (balance >= 0)` and optimistic locking `version`. |
| `expense_groups` & `group_members` | Group metadata, roles (`OWNER`, `MEMBER`), soft-deactivation (`is_active`, `left_at`) preserving historical accounting. |
| `expenses` & `expense_participants` | Expense header, `split_method`, `status` (`ACTIVE`, `REVERSED`), `reversed_by_expense_id`, and exact participant shares. |
| `settlements` | Payer, receiver, `amount`, `payment_method` (`WALLET`, `EXTERNAL`), `status` (`PENDING`, `COMPLETED`, `CANCELLED`), unique `reference_code`. |
| `wallet_transactions` | Immutable ledger recording funding, peer transfers, shared expenses, and settlement payments with `idempotency_key`. |
| `notifications` | In-app alerts for wallet, transfer, group, expense, and settlement activity. |

<img src="./assets/gradient-divider.svg" alt="" width="100%" />

## Prerequisites & Setup

### 1. Environment Variables (Supabase Session Pooler, Port 5432)

Copy `.env.example` to `.env` or export the variables (do **not** use Transaction Pooler port `6543`, because Flyway and Spring Data JPA/Hibernate require Session Pooler port `5432`):

```env
DB_URL=jdbc:postgresql://<POOLER-HOST>:5432/postgres?sslmode=require
DB_USERNAME=postgres.<PROJECT-REF>
DB_PASSWORD=<YOUR-SUPABASE-DB-PASSWORD>
SERVER_PORT=8080
JWT_SECRET=splitora-local-dev-jwt-secret-key-change-this-in-production-minimum-64-chars-long
CORS_ALLOWED_ORIGINS=http://localhost:5173,http://127.0.0.1:5173
```

### 2. Automated Test Database Setup (Isolated `splitora_test`)

Automated Maven tests (`application-test.yml`) run against an isolated local PostgreSQL database `splitora_test`:

```sql
CREATE ROLE splitora WITH LOGIN PASSWORD 'splitora_dev_password';
CREATE DATABASE splitora OWNER splitora;
CREATE DATABASE splitora_test OWNER splitora;
```

Or via Docker:

```bash
docker compose up -d
```

<img src="./assets/gradient-divider.svg" alt="" width="100%" />

## Startup & Testing Commands

### Backend (Java 21 + Spring Boot)

```bash
cd backend
mvn spring-boot:run
```

- API Base URL: `http://localhost:8080/api`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- Health Check: `http://localhost:8080/actuator/health`

Run backend tests:

```bash
cd backend
mvn test
```

### Frontend (React + Vite + TypeScript)

```bash
cd frontend
npm install
npm run dev
```

- Frontend URL: `http://localhost:5173`

Run frontend build & tests:

```bash
cd frontend
npm run build
npm test
```

<img src="./assets/gradient-divider.svg" alt="" width="100%" />

## Core REST API Endpoints

| Module | Method & Path | Description |
|---|---|---|
| Auth | `POST /api/auth/register` | Register user & create wallet |
| Auth | `POST /api/auth/login` | Authenticate & issue JWT |
| Users | `GET /api/users/me`, `PUT /api/users/me` | View / update profile |
| Users | `PUT /api/users/me/password` | Change password |
| Users | `GET /api/users/search?q=...` | Search active users |
| Wallet | `GET /api/wallet` | Wallet balance & summary |
| Wallet | `POST /api/wallet/add-funds` | Add simulated funds |
| Wallet | `POST /api/wallet/transfer` | Atomic peer-to-peer transfer |
| Groups | `POST /api/groups`, `GET /api/groups` | Create & list groups |
| Groups | `GET /api/groups/{id}`, `PUT /api/groups/{id}` | Group workspace & update |
| Groups | `POST /api/groups/{id}/members` | Add registered user |
| Groups | `DELETE /api/groups/{id}/members/{userId}` | Remove settled member |
| Groups | `GET /api/groups/{id}/debts` | Net balances & simplified transfers |
| Expenses | `POST /api/expenses`, `GET /api/expenses` | Record & list shared expenses |
| Expenses | `PUT /api/expenses/{id}` | Edit via audited reversal |
| Expenses | `POST /api/expenses/{id}/reverse` | Non-destructive expense reversal |
| Settlements | `GET /api/settlements`, `POST /api/settlements` | List & record settlements |
| Settlements | `POST /api/settlements/{id}/complete` | Complete pending settlement |
| Settlements | `POST /api/settlements/{id}/cancel` | Cancel pending settlement |
| Transactions | `GET /api/transactions` | Searchable, filterable, paginated ledger |
| Analytics | `GET /api/dashboard/summary`, `GET /api/analytics` | Real-time KPIs & chart series |
| Notifications | `GET /api/notifications`, `POST /api/notifications/read-all` | User notifications |
