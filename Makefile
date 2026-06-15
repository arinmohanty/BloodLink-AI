# BloodLink AI — common operations. Run from the repo root.
# (Requires Docker + Docker Compose; backend/frontend/ai targets need their toolchains.)

COMPOSE     := docker compose -f infra/docker-compose.yml --env-file infra/.env
COMPOSE_PROD := docker compose -f infra/docker-compose.prod.yml --env-file infra/.env.prod

.PHONY: help up down logs ps rebuild seed prod-up prod-down test test-backend test-frontend test-ai backend-run frontend-dev ai-dev

help:           ## Show this help
	@grep -E '^[a-zA-Z_-]+:.*?## .*$$' $(MAKEFILE_LIST) | awk 'BEGIN{FS=":.*?## "}{printf "  \033[36m%-16s\033[0m %s\n",$$1,$$2}'

# --- local dev stack ---
up:             ## Start the full dev stack (Postgres, MailHog, backend, ai, frontend)
	$(COMPOSE) up --build -d
down:           ## Stop the dev stack
	$(COMPOSE) down
logs:           ## Tail logs
	$(COMPOSE) logs -f
ps:             ## Show running services
	$(COMPOSE) ps
rebuild:        ## Rebuild images from scratch
	$(COMPOSE) build --no-cache

# --- production stack ---
prod-up:        ## Start the production stack (edge only exposed)
	$(COMPOSE_PROD) up --build -d
prod-down:      ## Stop the production stack
	$(COMPOSE_PROD) down

# --- tests ---
test: test-backend test-frontend test-ai   ## Run all test suites
test-backend:   ## Backend tests + coverage (needs Docker for Testcontainers)
	cd backend && mvn -B verify
test-frontend:  ## Frontend type-check + unit tests
	cd frontend && npm ci && npm run test && npm run build
test-ai:        ## AI service tests
	cd ai-service && pip install -r requirements.txt && pytest -q

# --- run a single service for development ---
backend-run:    ## Run the backend locally (needs JDK 21 + a Postgres on :5432)
	cd backend && mvn spring-boot:run
frontend-dev:   ## Vite dev server with API proxy
	cd frontend && npm run dev
ai-dev:         ## FastAPI with autoreload
	cd ai-service && uvicorn app.main:app --reload
