# Installation Guide

How to get BloodLink AI running — the easy way (Docker) and the manual way (each
service in its own toolchain, for development).

---

## 1. Prerequisites

| For… | You need |
|---|---|
| Easiest full run | **Docker Desktop** (with Compose v2) |
| Backend dev | **JDK 21** + **Maven 3.9** |
| Frontend dev | **Node.js 22** + npm |
| AI service dev | **Python 3.12** + pip |
| Source | **Git** |

> Check: `docker --version`, `java -version`, `node --version`, `python --version`.

## 2. Get the Code

```bash
git clone <repository-url> bloodlink-ai
cd bloodlink-ai
```

## 3. Quick Start (Docker — recommended)

```bash
cd infra
cp .env.example .env
# edit .env and set JWT_SECRET to >= 64 random chars:
#   openssl rand -base64 64
docker compose --env-file .env up --build
```

First boot pulls images, builds the three services, and Flyway applies the schema.
When logs settle:

| Service | URL |
|---|---|
| **App** | http://localhost:5173 |
| **API docs (Swagger)** | http://localhost:8080/swagger-ui.html |
| **Dev email inbox (MailHog)** | http://localhost:8025 |

The **dev profile seeds demo data**. Log in (password `Demo1234567`):

| Role | Email |
|---|---|
| Super Admin | `admin@bloodlink.dev` |
| Blood Bank Admin | `bank@bloodlink.dev` |
| Hospital Admin | `hospital@bloodlink.dev` |
| Emergency Operator | `operator@bloodlink.dev` |
| Donor | `donor1@bloodlink.dev` … `donor8@bloodlink.dev` |

Stop with `Ctrl-C`, then `docker compose --env-file .env down` (add `-v` to wipe data).

Shortcut: from the repo root, `make up` / `make down` / `make logs`.

## 4. Manual Setup (per service, for development)

### 4.1 PostgreSQL
Run PostgreSQL 16 with pgvector (easiest via Docker):
```bash
docker run -d --name bl-pg -e POSTGRES_DB=bloodlink \
  -e POSTGRES_USER=bloodlink -e POSTGRES_PASSWORD=bloodlink \
  -p 5432:5432 pgvector/pgvector:pg16
```

### 4.2 Backend (Spring Boot)
```bash
cd backend
export DB_URL=jdbc:postgresql://localhost:5432/bloodlink
export DB_USER=bloodlink DB_PASSWORD=bloodlink
export JWT_SECRET=$(openssl rand -base64 64)
export SPRING_PROFILES_ACTIVE=dev      # enables demo seed
mvn spring-boot:run
```
Backend on `:8080`; Flyway runs `V1__init.sql` automatically. Run tests with
`mvn verify` (needs Docker for Testcontainers).

### 4.3 AI Service (FastAPI)
```bash
cd ai-service
python -m venv .venv && source .venv/bin/activate   # Windows: .venv\Scripts\activate
pip install -r requirements.txt
uvicorn app.main:app --reload --port 8000
```
AI service on `:8000` (internal). Run tests with `pytest -q`.

### 4.4 Frontend (React + Vite)
```bash
cd frontend
npm install
npm run dev          # http://localhost:5173, proxies /api and /ws to :8080
```
Build: `npm run build`. Test: `npm run test`.

## 5. Configuration Reference

| Variable | Service | Purpose |
|---|---|---|
| `JWT_SECRET` | backend | JWT signing key (≥64 chars) — **required** |
| `DB_URL` / `DB_USER` / `DB_PASSWORD` | backend, ai | database connection |
| `SPRING_PROFILES_ACTIVE` | backend | `dev` (seed) / `prod` |
| `AI_BASE_URL` | backend | AI service URL (default `http://localhost:8000`) |
| `SMTP_HOST` / `SMTP_PORT` | backend | email (MailHog in dev) |
| `FRONTEND_BASE_URL` / `CORS_ORIGINS` | backend | SPA origin |
| `COOKIE_SECURE` / `SWAGGER_ENABLED` | backend | prod hardening |

Full templates: `infra/.env.example` (dev), `infra/.env.prod.example` (prod).

## 6. Verifying the Install

1. `GET http://localhost:8080/actuator/health` → `{"status":"UP"}`.
2. Register a donor at `/register` → a verification email appears in MailHog.
3. Click the link → log in → land on the donor dashboard.
4. Sign in as `bank@bloodlink.dev` → **Inventory** shows seeded units.
5. **AI down-test:** stop the `ai-service` container → emergency matching still returns
   a ranked list (flagged `degraded`), proving the platform runs without AI.

## 7. Troubleshooting

| Symptom | Cause / Fix |
|---|---|
| Backend exits immediately | `JWT_SECRET` unset/too short — set ≥64 chars |
| `port already allocated` | 5432/8080/5173 in use — stop the conflicting process or change the mapping |
| Flyway checksum error | schema changed under an applied migration — `down -v` to reset dev data |
| Emails not arriving | dev uses MailHog at :8025, not a real inbox; check SMTP vars in prod |
| AI features show "unavailable" | AI service down — expected degradation; start `ai-service` |
| Frontend 401 loops | backend not reachable on `:8080` or `CORS_ORIGINS` mismatch |
