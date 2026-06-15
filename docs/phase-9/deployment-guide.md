# BloodLink AI — Deployment Guide (Phase 9)

Four targets: **Local**, **Railway**, **Render**, **AWS**. All build from the same
per-service Dockerfiles — no code changes between environments (12-factor; config
is all environment variables).

```mermaid
flowchart LR
    Internet((Internet)) --> Edge[Nginx edge<br/>frontend container :80/443]
    Edge -->|/ static| SPA[SPA assets]
    Edge -->|/api, /ws| BE[backend :8080]
    BE --> PG[(PostgreSQL 16 + pgvector)]
    BE -->|internal http| AI[ai-service :8000]
    AI --> PG
    BE --> SMTP[(SMTP)]
```

Only the edge is public. Backend, AI service and Postgres are reachable only on the private network.

---

## 0. Prerequisites & Secrets

Generate the required secrets once:

```bash
# JWT secret (>= 64 chars)
openssl rand -base64 64
# strong DB password
openssl rand -base64 24
```

Required env vars (see `infra/.env.prod.example`): `DB_USER`, `DB_PASSWORD`,
`JWT_SECRET`, `PUBLIC_URL`, and SMTP settings. The backend **fails fast** if
`JWT_SECRET` or `DB_PASSWORD` is missing — a misconfigured deploy never starts in
an insecure state.

---

## 1. Local (Docker Compose)

The fastest path; full stack with seed data.

```bash
cd infra
cp .env.example .env          # set JWT_SECRET
docker compose --env-file .env up --build
```

| Service | URL |
|---|---|
| App (SPA) | http://localhost:5173 |
| API + Swagger | http://localhost:8080/swagger-ui.html |
| MailHog (dev emails) | http://localhost:8025 |

Demo logins (dev profile seeds them) — password `Demo1234567`:
`admin@bloodlink.dev`, `bank@bloodlink.dev`, `hospital@bloodlink.dev`,
`operator@bloodlink.dev`, `donor1@bloodlink.dev`.

**Production-style local run** (only edge exposed, no seed data):
```bash
cp .env.prod.example .env.prod   # fill in all values
docker compose -f docker-compose.prod.yml --env-file .env.prod up --build -d
# app at http://localhost (port 80)
```

Or via the Makefile: `make up` / `make prod-up` / `make down`.

---

## 2. Railway

Railway builds each Dockerfile as a service and injects env vars.

1. **Create a project** → add a **PostgreSQL** plugin. Note the `DATABASE_URL` it provides.
2. **Backend service** → "Deploy from repo", root `/backend`. Variables:
   - `DB_URL=jdbc:postgresql://<pg-host>:5432/<db>` (from the plugin's host/port/db)
   - `DB_USER`, `DB_PASSWORD` (from the plugin)
   - `JWT_SECRET`, `SPRING_PROFILES_ACTIVE=prod`, `COOKIE_SECURE=true`, `SWAGGER_ENABLED=false`
   - `AI_BASE_URL=http://<ai-service-internal-host>:8000` (Railway private networking)
   - `FRONTEND_BASE_URL` / `CORS_ORIGINS` = the public frontend URL
   - SMTP vars
3. **AI service** → root `/ai-service`. Variable: `AI_DATABASE_URL` = the Postgres URL (psycopg form). Keep it **private** (no public domain).
4. **Frontend service** → root `/frontend`. It's the edge; give it the public domain. Its Nginx proxies `/api` and `/ws` to the backend's private host — set the upstream in `nginx.conf` to the backend's Railway internal hostname (or front both behind Railway's networking).
5. Run the Flyway migration automatically on backend boot (it does). Verify `/actuator/health`.

> Tip: Railway's private networking means services reach each other by name; expose **only** the frontend publicly.

---

## 3. Render

Render uses a `render.yaml` blueprint or per-service setup.

1. **PostgreSQL**: create a Render Postgres instance (enable the `vector` extension via a one-off `CREATE EXTENSION vector;` — or use the pgvector image on a private service).
2. **Backend**: new **Web Service** from `/backend` (Docker). Health check path `/actuator/health/readiness`. Env: same as Railway (DB_URL/USER/PASSWORD, JWT_SECRET, profile=prod, AI_BASE_URL pointing at the AI service's internal address, SMTP).
3. **AI service**: new **Private Service** from `/ai-service` (not web-exposed). Env `AI_DATABASE_URL`.
4. **Frontend**: new **Web Service** from `/frontend` (the edge, public). Point its Nginx upstream at the backend service's internal hostname.
5. Set `autoDeploy` on the `main` branch so CI-green pushes roll out.

A starter blueprint:
```yaml
# render.yaml
services:
  - type: web
    name: bloodlink-frontend
    env: docker
    dockerfilePath: ./frontend/Dockerfile
  - type: web
    name: bloodlink-backend
    env: docker
    dockerfilePath: ./backend/Dockerfile
    healthCheckPath: /actuator/health/readiness
  - type: pserv
    name: bloodlink-ai
    env: docker
    dockerfilePath: ./ai-service/Dockerfile
databases:
  - name: bloodlink-db
    plan: starter
```

---

## 4. AWS

Two documented patterns.

### 4a. Single EC2 + Docker Compose (simplest, good for a demo/MVP)
1. Launch an EC2 instance (t3.small+), security group: inbound 80/443 only.
2. Install Docker + Compose; `git clone` the repo.
3. `cp infra/.env.prod.example infra/.env.prod` and fill in (use **AWS SES** for SMTP).
4. `docker compose -f infra/docker-compose.prod.yml --env-file infra/.env.prod up -d --build`.
5. Put an **ALB + ACM certificate** in front for TLS, or terminate TLS in the edge Nginx (uncomment the 443 block + mount certs).
6. Backups: the `pg-backup` sidecar writes nightly dumps to `infra/backups/`; sync them to **S3** with a cron + `aws s3 cp`.

### 4b. ECS Fargate + RDS (production-grade, scalable)
- **RDS for PostgreSQL 16** with the `pgvector` extension; store credentials in **Secrets Manager**.
- One **ECS service per container** (backend, ai-service, frontend) in a private subnet; the frontend behind an **ALB** in public subnets.
- Env/secrets injected from **Secrets Manager / SSM Parameter Store** (never baked into images).
- Images pushed to **ECR** (point the `release.yml` registry at ECR instead of GHCR).
- Autoscaling: scale the **stateless backend** on CPU; the AI service scales independently; Postgres scales via RDS instance class / read replicas (point the `analytics` reads at a replica — architecture §9).
- Health checks: ALB target group → `/actuator/health/readiness` (backend), `/health` (AI), `/` (frontend).

---

## 5. CI/CD

- **`.github/workflows/ci.yml`** runs on every push/PR: backend (`mvn verify` with Testcontainers + the JaCoCo 80% gate), frontend (`tsc` + Vitest + build), AI service (`pytest`), and a dependency audit. A red build blocks merge.
- **`.github/workflows/release.yml`** runs on a `v*` tag: builds and pushes all three images to GHCR (swap to ECR for AWS). The commented `deploy` job is where the platform rollout hook goes.

Recommended flow: PR → CI green → merge to `main` → tag `vX.Y.Z` → images published → platform auto-deploys (Railway/Render auto-deploy, or the ECS rollout step).

---

## 6. Post-Deploy Checklist

- [ ] `GET /actuator/health` is `UP`; AI `GET /health` is `UP` (internal)
- [ ] Flyway applied `V1__init.sql` (check `flyway_schema_history`)
- [ ] Register a test donor → verification email arrives via real SMTP
- [ ] Swagger is **disabled** in prod (`SWAGGER_ENABLED=false`)
- [ ] Refresh cookie is `Secure` + `SameSite=Strict` (DevTools → Application → Cookies)
- [ ] Only the edge is reachable from the internet (backend/AI/Postgres refuse external connections)
- [ ] Nightly `pg-backup` dumps are being written (and synced off-box)
- [ ] AI down-test: stop the AI service → emergency matching still returns ranked donors (`degraded: true`)
