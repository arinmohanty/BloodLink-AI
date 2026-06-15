"""Pydantic request/response models for the AI service API (the backend↔AI contract)."""
from __future__ import annotations

from pydantic import BaseModel, Field


# ---- AI-1 matching ----------------------------------------------------------

class CandidateIn(BaseModel):
    donor_id: str
    blood_group: str
    lat: float
    lng: float
    days_since_last_donation: int | None = None
    accepted_alerts: int = 0
    total_alerts: int = 0


class MatchRequest(BaseModel):
    requested_group: str
    lat: float
    lng: float
    radius_km: float = 50.0
    limit: int = 20
    candidates: list[CandidateIn] = Field(default_factory=list)
    use_synthetic: bool = False  # demo mode: rank against the generated donor pool


class ScoreFactorOut(BaseModel):
    name: str
    weight: float
    normalized: float
    detail: str


class MatchedDonorOut(BaseModel):
    donor_id: str
    blood_group: str
    distance_km: float
    days_since_last_donation: int | None
    historical_response_rate: float
    predicted_response_prob: float | None
    total_score: float
    factors: list[ScoreFactorOut]


class MatchResponse(BaseModel):
    model_name: str = "DONOR_MATCHING"
    model_version: str
    degraded: bool = False
    donors: list[MatchedDonorOut]


# ---- AI-2 forecasting -------------------------------------------------------

class ForecastRequest(BaseModel):
    blood_group: str
    horizon: str = "WEEKLY"  # WEEKLY | MONTHLY | QUARTERLY
    use_synthetic: bool = True
    # optional caller-supplied history: list of {date, units}
    history: list[dict] | None = None


class ForecastPointOut(BaseModel):
    period_start: str
    predicted_units: float
    lower_bound: float
    upper_bound: float


class ModelForecastOut(BaseModel):
    model_name: str
    horizon: str
    mape: float | None
    points: list[ForecastPointOut]


class ForecastResponse(BaseModel):
    blood_group: str
    champion: str
    models: list[ModelForecastOut]


# ---- AI-3 shortage ----------------------------------------------------------

class ShortageItemIn(BaseModel):
    blood_group: str
    component: str = "WHOLE_BLOOD"
    current_units: int


class ShortageRequest(BaseModel):
    items: list[ShortageItemIn]
    use_synthetic_demand: bool = True


class ShortageItemOut(BaseModel):
    blood_group: str
    component: str
    current_units: int
    days_until_shortage: int | None
    risk_level: str
    recommendation: str


class ShortageResponse(BaseModel):
    assessments: list[ShortageItemOut]


# ---- AI-4 response prediction -----------------------------------------------

class ResponsePredictRequest(BaseModel):
    distance_km: float
    days_since_last_donation: int | None = None
    prior_donations: int = 0
    engagement_score: float = Field(0.5, ge=0.0, le=1.0)


class ResponsePredictResponse(BaseModel):
    probability: float
    confidence: float
    model_version: str
    auc: float | None  # holdout AUC of the serving model (monitoring)


class ResponseBatchItem(BaseModel):
    donor_id: str
    distance_km: float
    days_since_last_donation: int | None = None
    prior_donations: int = 0
    engagement_score: float = Field(0.5, ge=0.0, le=1.0)


class ResponseBatchRequest(BaseModel):
    items: list[ResponseBatchItem]


class ResponseBatchResultItem(BaseModel):
    donor_id: str
    probability: float
    confidence: float


class ResponseBatchResponse(BaseModel):
    model_version: str
    auc: float | None
    results: list[ResponseBatchResultItem]


# ---- AI-5 campaign generation -----------------------------------------------

class CampaignRequest(BaseModel):
    blood_group: str
    risk_level: str = "HIGH"
    city: str | None = None
    channel: str = "SMS"           # SMS | EMAIL | PUSH
    radius_km: float = 25.0
    days_until_shortage: int | None = None


class CampaignResponse(BaseModel):
    channel: str
    subject: str | None
    content: str
    audience: dict
    rationale: str
    warnings: list[str]
    model_version: str = "v1.0"


# ---- AI-6 chatbot -----------------------------------------------------------

class ChatRequest(BaseModel):
    message: str
    history: list[dict] = Field(default_factory=list)


class ChatSource(BaseModel):
    title: str
    section: str
    category: str


class ChatResponse(BaseModel):
    answer: str
    sources: list[ChatSource]
    refused: bool
    confidence: float
    model_version: str


# ---- models registry --------------------------------------------------------

class ModelVersionOut(BaseModel):
    model_name: str
    version: str
    trained_at: str
    metrics: dict
    is_champion: bool
