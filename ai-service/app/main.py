"""BloodLink AI — FastAPI ML microservice.

Internal-only (never exposed through the edge); the Spring backend calls it and
mediates all AI results to users. AI is advisory: the platform functions with this
service down (architecture AD-3), so endpoints are designed to fail fast and the
backend has rule-based fallbacks.
"""
from __future__ import annotations

import logging
import time

from fastapi import FastAPI, Request

from app import schemas, service
from app.registry import registry

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(name)s %(message)s")
log = logging.getLogger("bloodlink-ai")

app = FastAPI(
    title="BloodLink AI Service",
    version="1.0",
    description="Donor matching, demand & shortage forecasting, response prediction, "
                "campaign generation, RAG chatbot.",
)


@app.middleware("http")
async def correlation_and_timing(request: Request, call_next):
    start = time.perf_counter()
    request_id = request.headers.get("X-Request-Id", "-")
    response = await call_next(request)
    elapsed_ms = (time.perf_counter() - start) * 1000
    response.headers["X-Request-Id"] = request_id
    response.headers["X-Latency-Ms"] = f"{elapsed_ms:.1f}"
    log.info("%s %s -> %s (%.1f ms) [req=%s]",
             request.method, request.url.path, response.status_code, elapsed_ms, request_id)
    return response


@app.get("/health")
def health() -> dict:
    return {"status": "UP"}


@app.post("/v1/match", response_model=schemas.MatchResponse, tags=["AI-1 matching"])
def match(req: schemas.MatchRequest) -> schemas.MatchResponse:
    return service.run_match(req)


@app.post("/v1/forecasts", response_model=schemas.ForecastResponse, tags=["AI-2 demand"])
def forecasts(req: schemas.ForecastRequest) -> schemas.ForecastResponse:
    return service.run_forecast(req)


@app.post("/v1/shortage/evaluate", response_model=schemas.ShortageResponse, tags=["AI-3 shortage"])
def shortage_eval(req: schemas.ShortageRequest) -> schemas.ShortageResponse:
    return service.run_shortage(req)


@app.post("/v1/response-probability", response_model=schemas.ResponsePredictResponse, tags=["AI-4 response"])
def response_probability(req: schemas.ResponsePredictRequest) -> schemas.ResponsePredictResponse:
    return service.run_response_prediction(req)


@app.post("/v1/response-probability/batch", response_model=schemas.ResponseBatchResponse, tags=["AI-4 response"])
def response_probability_batch(req: schemas.ResponseBatchRequest) -> schemas.ResponseBatchResponse:
    return service.run_response_batch(req)


@app.post("/v1/campaigns/generate", response_model=schemas.CampaignResponse, tags=["AI-5 campaign"])
def generate_campaign(req: schemas.CampaignRequest) -> schemas.CampaignResponse:
    return service.run_campaign(req)


@app.post("/v1/chat", response_model=schemas.ChatResponse, tags=["AI-6 chatbot"])
def chat(req: schemas.ChatRequest) -> schemas.ChatResponse:
    return service.run_chat(req)


@app.get("/v1/models", response_model=list[schemas.ModelVersionOut], tags=["registry"])
def models() -> list[schemas.ModelVersionOut]:
    return [schemas.ModelVersionOut(**vars(v)) for v in registry.all()]


@app.on_event("startup")
def warm_up() -> None:
    # Register baseline model versions so /v1/models is populated on first boot.
    registry.register("DONOR_MATCHING", "v1.0", {"type": "weighted-rules"})
    registry.register("DEMAND_XGB", "v1.0", {"type": "xgboost"})
    registry.register("SHORTAGE", "v1.0", {"type": "depletion-sim"})
    registry.register("CAMPAIGN_GEN", "v1.0", {"type": "template-slotfill"})
    registry.register("CHATBOT", "v1.0-tfidf", {"type": "rag-tfidf"})
    # Train AI-4 at startup so its AUC is available to /v1/models and first calls
    # don't pay the training cost; trained on the synthetic alert history.
    try:
        from app.models.response import response_model
        auc = response_model.train(service.synthetic_data()["alerts"])
        registry.register("RESPONSE_PREDICTION", "v1.0", {"auc": round(auc, 3)})
        log.info("AI-4 trained: holdout AUC=%.3f", auc)
    except Exception:  # never block startup on model training
        log.exception("AI-4 training failed; response prediction will train on first call")
    log.info("AI service ready.")
