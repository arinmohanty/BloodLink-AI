"""Synthetic data generator (E8-F2).

Produces realistic donors, donation history, and blood-request demand with weekly
and seasonal structure, so the AI models can be trained and demoed without real
data (academic context). Deterministic given a seed → reproducible viva demos.

Documented assumptions (defensible in the report):
  * Demand has a weekly cycle (weekday > weekend trauma/surgery load), a yearly
    seasonal swell (festival/accident season), a slow upward trend, and noise.
  * Group mix of demand follows population frequency, perturbed per region.
  * Donor response to alerts depends on recency, frequency, distance and an
    intrinsic per-donor reliability — the signal AI-4 must learn.
"""
from __future__ import annotations

from dataclasses import dataclass

import numpy as np
import pandas as pd

from app.domain import BLOOD_GROUPS, GROUP_FREQUENCY


@dataclass
class SyntheticConfig:
    seed: int = 42
    n_donors: int = 2000
    history_days: int = 730  # two years
    base_daily_demand: float = 18.0
    center_lat: float = 20.29  # Bhubaneswar
    center_lng: float = 85.84
    spread_deg: float = 0.6


def _rng(seed: int) -> np.random.Generator:
    return np.random.default_rng(seed)


def generate_donors(cfg: SyntheticConfig) -> pd.DataFrame:
    rng = _rng(cfg.seed)
    n = cfg.n_donors
    groups = rng.choice(BLOOD_GROUPS, size=n, p=[GROUP_FREQUENCY[g] for g in BLOOD_GROUPS])
    # intrinsic engagement ~ Beta: wider spread so the population has clearly
    # high- and low-engagement donors for AI-4 to separate.
    reliability = rng.beta(1.7, 1.7, size=n)
    return pd.DataFrame({
        "donor_id": [f"D{i:05d}" for i in range(n)],
        "blood_group": groups,
        "lat": cfg.center_lat + rng.normal(0, cfg.spread_deg / 3, n),
        "lng": cfg.center_lng + rng.normal(0, cfg.spread_deg / 3, n),
        "age": rng.integers(18, 65, n),
        "reliability": reliability,
        # frequency: lifetime donations so far (drives "experienced donor" effects)
        "prior_donations": rng.poisson(3, n),
    })


def generate_demand_series(cfg: SyntheticConfig) -> pd.DataFrame:
    """Daily demand (units requested) per blood group with weekly+yearly seasonality."""
    rng = _rng(cfg.seed + 1)
    dates = pd.date_range(end=pd.Timestamp.today().normalize(), periods=cfg.history_days, freq="D")
    t = np.arange(len(dates))

    # shared demand drivers
    trend = 1.0 + 0.00025 * t                                   # slow growth
    weekly = 1.0 + 0.18 * np.sin(2 * np.pi * (dates.dayofweek.values) / 7 - 0.6)
    weekend_dip = np.where(dates.dayofweek.values >= 5, 0.82, 1.0)
    yearly = 1.0 + 0.22 * np.sin(2 * np.pi * t / 365.25)        # seasonal swell

    rows = []
    for g in BLOOD_GROUPS:
        share = GROUP_FREQUENCY[g]
        base = cfg.base_daily_demand * share / max(GROUP_FREQUENCY.values())
        noise = rng.normal(1.0, 0.12, len(dates))
        demand = base * trend * weekly * weekend_dip * yearly * noise
        demand = np.clip(np.round(demand), 0, None).astype(int)
        rows.append(pd.DataFrame({"date": dates, "blood_group": g, "units": demand}))
    return pd.concat(rows, ignore_index=True)


def generate_alert_history(cfg: SyntheticConfig, donors: pd.DataFrame, n_alerts: int = 8000) -> pd.DataFrame:
    """Past emergency alerts with realistic accept/decline labels for AI-4 training.

    P(accept) rises with reliability and donation frequency, falls with distance and
    very-recent prior donation — a learnable, non-trivial signal.
    """
    rng = _rng(cfg.seed + 2)
    idx = rng.integers(0, len(donors), n_alerts)
    sample = donors.iloc[idx].reset_index(drop=True)

    distance_km = rng.gamma(2.0, 6.0, n_alerts)                  # skewed, mostly near
    days_since_last = rng.integers(0, 400, n_alerts)
    recency_penalty = np.where(days_since_last < 90, -0.9, 0.0)  # not yet eligible-ish
    freq_boost = np.clip(sample["prior_donations"].values / 8.0, 0, 0.7)

    # Strong, deterministic drivers so the relationship is genuinely learnable
    # (the residual Bernoulli draw is the only irreducible noise).
    logit = (
        -0.2
        + 3.6 * (sample["reliability"].values - 0.5)   # engagement is the dominant signal
        - 0.07 * distance_km
        + recency_penalty
        + freq_boost
    )
    p_accept = 1.0 / (1.0 + np.exp(-logit))
    accepted = rng.random(n_alerts) < p_accept

    return pd.DataFrame({
        "donor_id": sample["donor_id"].values,
        "distance_km": distance_km,
        "days_since_last_donation": days_since_last,
        "prior_donations": sample["prior_donations"].values,
        "reliability": sample["reliability"].values,
        "accepted": accepted.astype(int),
    })


def generate_all(cfg: SyntheticConfig | None = None) -> dict[str, pd.DataFrame]:
    cfg = cfg or SyntheticConfig()
    donors = generate_donors(cfg)
    return {
        "donors": donors,
        "demand": generate_demand_series(cfg),
        "alerts": generate_alert_history(cfg, donors),
    }
