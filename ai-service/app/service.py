"""Service layer: bridges the API schemas to the model functions, holding the
shared synthetic dataset and translating between wire types and domain types.
"""
from __future__ import annotations

from functools import lru_cache

import pandas as pd

from app.config import get_settings
from app.data.synthetic import SyntheticConfig, generate_all
from app.models import matching, demand, shortage, campaign
from app.models.response import response_model
from app.models.chatbot import chatbot
from app.registry import registry
from app import schemas


@lru_cache
def synthetic_data() -> dict[str, pd.DataFrame]:
    cfg = SyntheticConfig(seed=get_settings().synthetic_seed)
    return generate_all(cfg)


def _model_version(name: str, default: str = "v1.0") -> str:
    mv = registry.champion(name)
    return mv.version if mv else default


# ---- AI-1 -------------------------------------------------------------------

def run_match(req: schemas.MatchRequest) -> schemas.MatchResponse:
    if req.use_synthetic or not req.candidates:
        donors = synthetic_data()["donors"]
        alerts = synthetic_data()["alerts"]
        # per-donor alert tallies for the response-rate factor
        tally = alerts.groupby("donor_id")["accepted"].agg(["sum", "count"])
        candidates = []
        for row in donors.itertuples():
            t = tally.loc[row.donor_id] if row.donor_id in tally.index else None
            candidates.append(matching.Candidate(
                donor_id=row.donor_id, blood_group=row.blood_group,
                lat=row.lat, lng=row.lng,
                days_since_last_donation=None,
                accepted_alerts=int(t["sum"]) if t is not None else 0,
                total_alerts=int(t["count"]) if t is not None else 0,
            ))
    else:
        candidates = [
            matching.Candidate(
                donor_id=c.donor_id, blood_group=c.blood_group, lat=c.lat, lng=c.lng,
                days_since_last_donation=c.days_since_last_donation,
                accepted_alerts=c.accepted_alerts, total_alerts=c.total_alerts,
            )
            for c in req.candidates
        ]

    ranked = matching.rank_donors(candidates, req.requested_group, req.lat, req.lng,
                                  req.radius_km, req.limit)
    return schemas.MatchResponse(
        model_version=_model_version("DONOR_MATCHING"),
        degraded=False,
        donors=[
            schemas.MatchedDonorOut(
                donor_id=d.donor_id, blood_group=d.blood_group, distance_km=d.distance_km,
                days_since_last_donation=d.days_since_last_donation,
                historical_response_rate=d.historical_response_rate,
                predicted_response_prob=d.predicted_response_prob,
                total_score=d.total_score,
                factors=[schemas.ScoreFactorOut(**vars(f)) for f in d.factors],
            )
            for d in ranked
        ],
    )


# ---- AI-2 -------------------------------------------------------------------

def run_forecast(req: schemas.ForecastRequest) -> schemas.ForecastResponse:
    if req.history:
        series = pd.DataFrame(req.history)
    else:
        all_demand = synthetic_data()["demand"]
        series = all_demand[all_demand["blood_group"] == req.blood_group][["date", "units"]]

    result = demand.forecast(series, req.horizon)
    return schemas.ForecastResponse(
        blood_group=req.blood_group,
        champion=result["champion"],
        models=[
            schemas.ModelForecastOut(
                model_name=m.model, horizon=m.horizon, mape=m.mape,
                points=[schemas.ForecastPointOut(**vars(p)) for p in m.points],
            )
            for m in result["models"]
        ],
    )


# ---- AI-3 -------------------------------------------------------------------

def run_shortage(req: schemas.ShortageRequest) -> schemas.ShortageResponse:
    demand_df = synthetic_data()["demand"]
    out: list[schemas.ShortageItemOut] = []
    for item in req.items:
        series = demand_df[demand_df["blood_group"] == item.blood_group][["date", "units"]]
        fc = demand.forecast(series, "MONTHLY")
        champ = next((m for m in fc["models"] if m.model == fc["champion"]), fc["models"][0])
        weekly_units = [p.predicted_units for p in champ.points]
        daily = shortage.weekly_forecast_to_daily(weekly_units)
        a = shortage.assess(item.blood_group, item.component, item.current_units, daily)
        out.append(schemas.ShortageItemOut(**vars(a)))
    return schemas.ShortageResponse(assessments=out)


# ---- AI-4 -------------------------------------------------------------------

def run_response_prediction(req: schemas.ResponsePredictRequest) -> schemas.ResponsePredictResponse:
    response_model.ensure_trained(synthetic_data()["alerts"])
    pred = response_model.predict(
        distance_km=req.distance_km,
        days_since_last_donation=req.days_since_last_donation,
        prior_donations=req.prior_donations,
        engagement_score=req.engagement_score,
    )
    return schemas.ResponsePredictResponse(
        probability=pred.probability, confidence=pred.confidence,
        model_version=response_model.version, auc=response_model.auc,
    )


def run_response_batch(req: schemas.ResponseBatchRequest) -> schemas.ResponseBatchResponse:
    response_model.ensure_trained(synthetic_data()["alerts"])
    results = []
    for item in req.items:
        p = response_model.predict(
            distance_km=item.distance_km,
            days_since_last_donation=item.days_since_last_donation,
            prior_donations=item.prior_donations,
            engagement_score=item.engagement_score,
        )
        results.append(schemas.ResponseBatchResultItem(
            donor_id=item.donor_id, probability=p.probability, confidence=p.confidence))
    return schemas.ResponseBatchResponse(
        model_version=response_model.version, auc=response_model.auc, results=results)


# ---- AI-5 -------------------------------------------------------------------

def run_campaign(req: schemas.CampaignRequest) -> schemas.CampaignResponse:
    c = campaign.generate(
        blood_group=req.blood_group, risk=req.risk_level, city=req.city,
        channel=req.channel, radius_km=req.radius_km,
        days_until_shortage=req.days_until_shortage,
    )
    return schemas.CampaignResponse(
        channel=c.channel, subject=c.subject, content=c.content,
        audience=c.audience.to_dict(), rationale=c.rationale, warnings=c.warnings,
    )


# ---- AI-6 -------------------------------------------------------------------

def run_chat(req: schemas.ChatRequest) -> schemas.ChatResponse:
    ans = chatbot.answer(req.message)
    return schemas.ChatResponse(
        answer=ans.answer,
        sources=[schemas.ChatSource(title=s.title, section=s.section, category=s.category)
                 for s in ans.sources],
        refused=ans.refused, confidence=ans.confidence, model_version=chatbot.version,
    )
