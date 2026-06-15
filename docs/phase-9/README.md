# Phase 9 — Deployment

Roadmap week 15. Containerization, CI/CD, and the four-target deployment guide.

- **[Deployment Guide](deployment-guide.md)** — Local · Railway · Render · AWS, with a post-deploy checklist.

## Delivered

```
infra/docker-compose.yml         dev stack (Postgres+pgvector, MailHog, backend, ai, frontend)
infra/docker-compose.prod.yml    prod stack — ONLY the edge exposed; nightly pg-backup sidecar
infra/.env.example               dev env template
infra/.env.prod.example          prod env template (fail-fast required vars)
backend/Dockerfile               multi-stage (maven→JRE-alpine), non-root, healthcheck
frontend/Dockerfile + nginx.conf multi-stage (node→nginx), the edge (serves SPA + proxies /api,/ws)
ai-service/Dockerfile            python:3.12-slim, non-root, healthcheck
*/.dockerignore                  lean build contexts
.github/workflows/ci.yml         build+test all three services + dependency audit on every push/PR
.github/workflows/release.yml    on v* tag → build+push images to GHCR (matrix per service)
Makefile                         up / prod-up / test / *-dev one-liners
```

All compose + workflow YAML **validated** (parses clean) on this machine; Docker
isn't installed here, so images weren't built locally — they build in CI and per the
guide. The Dockerfiles were authored in earlier phases and are unchanged.

## Design decisions (viva notes)

1. **The frontend container *is* the edge.** Its Nginx serves the hashed SPA assets and reverse-proxies `/api` and `/ws` to the backend — so "the SPA host" and "the API gateway" are one hardened, public-facing surface. The prod compose publishes only this container; backend, AI service and Postgres have no host ports at all.
2. **Misconfiguration fails closed.** `JWT_SECRET` and `DB_PASSWORD` use Compose's `:?` required-variable syntax and the backend re-checks at boot — a deploy missing a secret never starts, rather than starting insecure. Prod profile also forces `COOKIE_SECURE=true` and `SWAGGER_ENABLED=false`.
3. **One build, four targets.** Every platform consumes the same Dockerfiles; only environment variables differ (12-factor). Railway/Render get per-service deploys with private networking; AWS gets both a simple EC2-Compose path and a production ECS-Fargate-+-RDS pattern.
4. **CI gates merges, tags ship.** `ci.yml` runs the full test matrix (incl. backend Testcontainers + the JaCoCo 80% gate) on every PR; `release.yml` only builds/pushes images on a version tag — so `main` is always releasable and releases are deliberate.
5. **Backups and the AI-down test are in the checklist.** The prod stack runs a nightly `pg_dump` sidecar (retaining 14 days), and the post-deploy checklist explicitly includes stopping the AI service to confirm emergency matching still works in `degraded` mode — the AD-3 guarantee, verified in production, not just asserted.

## Status

✅ Containerization, prod compose, CI/CD pipelines, env templates, Makefile, and the
four-platform guide are complete. Actually pushing to a live platform is an account-
specific step the guide walks through end to end.
