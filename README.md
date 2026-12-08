# ColabSpace — PoC (v0.1)

ColabSpace is a self-hostable, AI-assisted collaboration platform for software development teams, providing project-scoped discussions, task coordination, activity timelines, read-only GitHub webhook tracking, and assistive AI insights.

## Architecture & Tech Stack

- **Backend (`backend/`)**: Java 17, Spring Boot 3.5, Spring Security (stateless JWT), Spring Data JPA, Flyway migrations, PostgreSQL 16 (with `local` H2 PostgreSQL-mode profile for zero-Docker runs), OpenAPI/Swagger UI (`/swagger-ui.html`).
- **Frontend (`frontend/`)**: React 18, TypeScript, Vite, Tailwind CSS, React Router, TanStack Query, Vitest.
- **Deployment**: Docker Compose (`postgres` + `backend` + `frontend` Nginx reverse proxy) & GitHub Actions CI.

### Modular Monolith Packages (`com.colabspace`)

| Module | Responsibilities |
| --- | --- |
| `auth` | Registration, BCrypt password hashing, JWT issuance/validation, `/api/auth/me` |
| `project` | Project creation, `ADMIN` / `MEMBER` RBAC, project-level isolation guard |
| `discussion` | Threads, replies, `@username` mentions, recorded conclusions (`OPEN` / `RESOLVED`) |
| `task` | Task lifecycle; **Project Admin-only** assignment/reassignment; Members can update status on assigned tasks |
| `activity` | Centralized timeline and project dashboard metrics |
| `repository` | Read-only repository links (no PATs/OAuth tokens stored), HMAC-SHA256 webhook verification (`X-Hub-Signature-256`), built-in demo event simulator |
| `ai` | Explicit project + per-request consent gates, read-only `AiContextBuilder`, `OpenAiCompatibleAiProvider` + `OfflineFallbackAiProvider`, structured JSON outputs with entity references |

## Security Guarantees

1. **No repository write access & zero stored repository tokens**: Only public owner/repo metadata and an incoming webhook HMAC secret are stored.
2. **Constant-time webhook verification**: `POST /api/webhooks/github/{projectId}` validates `X-Hub-Signature-256` with `MessageDigest.isEqual`.
3. **Project-level isolation**: Every project-scoped endpoint checks `ProjectMember` membership via `ProjectAccessGuard`.
4. **Explicit AI authorization**: AI analysis is blocked unless both `project.aiEnabled == true` (Admin-controlled) and `consentConfirmed == true` on the request.

## Running Locally (Zero-Docker Demo Mode)

### 1. Start the Backend (`local` default profile with seeded demo data)

By default, Spring Boot activates the `local` profile (file-backed H2 in `.colabspace-data/` in PostgreSQL compatibility mode, plus seeded demo accounts). For PostgreSQL, pass `--spring.profiles.active=postgres` (used automatically in `docker-compose.yml`).

```powershell
mvn -f backend\pom.xml spring-boot:run
```

Seeded demo accounts (password `password123`):
- **Alice Chen (Project Admin)**: `alice@colabspace.dev`
- **Bob Rivera (Project Member)**: `bob@colabspace.dev`

Swagger UI is available at `http://localhost:8080/swagger-ui.html`.

### 2. Start the Frontend

```powershell
cd frontend
npm.cmd install
npm.cmd run dev
```

Open `http://localhost:5173`. Vite proxies `/api` requests to `http://localhost:8080`.

## Running with Docker Compose

```bash
cp .env.example .env
docker compose up --build
```

- Frontend: `http://localhost:3000`
- Backend API & Swagger: `http://localhost:8080/swagger-ui.html`
- PostgreSQL: `localhost:5432`

## Running Tests

### Backend (JUnit 5 + MockMvc + Flyway + H2)

```bash
mvn -f backend/pom.xml test
```

### Frontend (Vitest + TypeScript check + Vite build)

```bash
cd frontend
npm test
npm run build
```
