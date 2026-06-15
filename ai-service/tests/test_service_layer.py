"""Service-layer tests: exercise the schema↔model bridge end-to-end (pydantic
available locally; FastAPI not required)."""
from __future__ import annotations

from app import service, schemas
from app.domain import BLOOD_GROUPS


def test_match_service_excludes_incompatible_and_respects_limit():
    res = service.run_match(schemas.MatchRequest(
        requested_group="O-", lat=20.29, lng=85.84, radius_km=60, limit=5, use_synthetic=True))
    assert len(res.donors) <= 5
    # O- recipients can only receive O- red cells
    assert all(d.blood_group == "O-" for d in res.donors)
    # ranked descending by score, every donor explained
    scores = [d.total_score for d in res.donors]
    assert scores == sorted(scores, reverse=True)
    assert all(len(d.factors) == 4 for d in res.donors)


def test_shortage_service_returns_one_assessment_per_item():
    req = schemas.ShortageRequest(items=[
        schemas.ShortageItemIn(blood_group="O-", current_units=4),
        schemas.ShortageItemIn(blood_group="AB+", current_units=300),
    ])
    res = service.run_shortage(req)
    assert len(res.assessments) == 2
    by_group = {a.blood_group: a for a in res.assessments}
    assert by_group["O-"].risk_level in {"HIGH", "CRITICAL"}        # scarce
    assert by_group["AB+"].risk_level in {"LOW", "MEDIUM"}          # plentiful


def test_forecast_service_returns_points_for_all_horizons():
    for horizon, expected in [("WEEKLY", 4), ("MONTHLY", 12), ("QUARTERLY", 26)]:
        res = service.run_forecast(schemas.ForecastRequest(blood_group="O+", horizon=horizon))
        champ = next(m for m in res.models if m.model_name == res.champion)
        assert len(champ.points) == expected


def test_chat_service_grounds_and_guards():
    blocked = service.run_chat(schemas.ChatRequest(message="diagnose my fever please"))
    assert blocked.refused is True
    ok = service.run_chat(schemas.ChatRequest(message="what is the universal donor blood group?"))
    assert ok.refused is False
    assert ok.sources  # cited


def test_campaign_service_targets_compatible_groups_for_every_group():
    for g in BLOOD_GROUPS:
        res = service.run_campaign(schemas.CampaignRequest(blood_group=g, risk_level="HIGH", city="Test"))
        assert res.audience["compatibleGroups"]
        assert g == res.audience["compatibleGroups"][0]  # exact group always included first
