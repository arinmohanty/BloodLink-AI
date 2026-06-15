"""Model-logic tests that run with numpy/pandas/sklearn/xgboost only (no FastAPI,
no Prophet) — the pieces verifiable in the dev environment.
"""
from __future__ import annotations

import math

from app.data.synthetic import SyntheticConfig, generate_all
from app.models import matching, demand, shortage


def test_synthetic_data_is_deterministic_and_shaped():
    a = generate_all(SyntheticConfig(seed=7, n_donors=300))
    b = generate_all(SyntheticConfig(seed=7, n_donors=300))
    assert a["donors"].equals(b["donors"])               # reproducible
    assert len(a["donors"]) == 300
    assert set(a["demand"]["blood_group"].unique()) == {
        "A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-"}
    assert a["alerts"]["accepted"].isin([0, 1]).all()
    # the synthetic signal must be learnable: reliable donors accept more
    hi = a["alerts"][a["alerts"]["reliability"] > 0.7]["accepted"].mean()
    lo = a["alerts"][a["alerts"]["reliability"] < 0.3]["accepted"].mean()
    assert hi > lo


def test_haversine_known_distance():
    # Bhubaneswar → Cuttack is ~22 km
    d = matching.haversine_km(20.2961, 85.8245, 20.4625, 85.8830)
    assert 15 < d < 30


def test_matching_filters_incompatible_and_ranks_by_score():
    cands = [
        matching.Candidate("near_exact", "O-", 20.30, 85.84, days_since_last_donation=200, accepted_alerts=8, total_alerts=10),
        matching.Candidate("far_exact", "O-", 21.50, 86.90, days_since_last_donation=200),
        matching.Candidate("incompatible", "A+", 20.30, 85.84, days_since_last_donation=200),
    ]
    ranked = matching.rank_donors(cands, requested_group="O-", lat=20.29, lng=85.84, radius_km=50, limit=10)
    ids = [r.donor_id for r in ranked]
    assert "incompatible" not in ids          # A+ cannot donate to O-
    assert ids[0] == "near_exact"             # closer + better history ranks first
    # every donor carries an explainable 4-factor breakdown
    assert {f.name for f in ranked[0].factors} == {"distance", "recency", "response", "exact_match"}


def test_demand_forecast_xgb_runs_and_is_reasonable():
    data = generate_all(SyntheticConfig(seed=11, n_donors=100))
    series = data["demand"][data["demand"]["blood_group"] == "O+"][["date", "units"]]
    result = demand.forecast(series, "WEEKLY")
    xgb = next(m for m in result["models"] if m.model == "DEMAND_XGB")
    assert len(xgb.points) == 4
    assert all(p.predicted_units >= 0 for p in xgb.points)
    assert all(p.lower_bound <= p.predicted_units <= p.upper_bound for p in xgb.points)
    # on this clean synthetic series the model should fit reasonably
    assert xgb.mape is None or xgb.mape < 0.5


def test_shortage_simulation_flags_critical():
    # 10 units, ~8 units/day demand → runs out fast → CRITICAL
    daily = [8.0] * 30
    a = shortage.assess("O-", "WHOLE_BLOOD", current_units=10, daily_demand_forecast=daily)
    assert a.risk_level == "CRITICAL"
    assert a.days_until_shortage is not None and a.days_until_shortage <= 3

    # plenty of stock, low demand → LOW, no shortage day within horizon
    calm = shortage.assess("O+", "WHOLE_BLOOD", current_units=500, daily_demand_forecast=[5.0] * 30)
    assert calm.risk_level == "LOW"
    assert calm.days_until_shortage is None


def test_weekly_to_daily_spread():
    daily = shortage.weekly_forecast_to_daily([70.0, 140.0])
    assert len(daily) == 14
    assert math.isclose(daily[0], 10.0)
    assert math.isclose(daily[7], 20.0)
