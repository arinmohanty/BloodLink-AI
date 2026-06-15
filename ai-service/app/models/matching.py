"""AI-1 — Emergency donor matching.

Transparent weighted scoring over a compatible/eligible candidate set. Every score
ships with a per-factor breakdown so operators see *why* a donor ranks where they
do — and so this stays the explainable fallback when the optional AI-4 probability
is unavailable. The Java backend's EmergencyService implements the same model as
its degraded mode; this is the canonical reference.
"""
from __future__ import annotations

import math
from dataclasses import dataclass

from app.domain import COMPATIBLE_DONORS

# factor weights (sum to 1.0) — surfaced in the response for transparency
W_DISTANCE = 0.40
W_RECENCY = 0.25
W_RESPONSE_RATE = 0.25
W_EXACT_MATCH = 0.10


def haversine_km(lat1: float, lng1: float, lat2: float, lng2: float) -> float:
    r = 6371.0
    dlat = math.radians(lat2 - lat1)
    dlng = math.radians(lng2 - lng1)
    a = (math.sin(dlat / 2) ** 2
         + math.cos(math.radians(lat1)) * math.cos(math.radians(lat2)) * math.sin(dlng / 2) ** 2)
    return r * 2 * math.atan2(math.sqrt(a), math.sqrt(1 - a))


@dataclass
class Candidate:
    donor_id: str
    blood_group: str
    lat: float
    lng: float
    days_since_last_donation: int | None
    accepted_alerts: int = 0
    total_alerts: int = 0
    predicted_response_prob: float | None = None  # AI-4, optional


@dataclass
class ScoreFactor:
    name: str
    weight: float
    normalized: float
    detail: str


@dataclass
class ScoredDonor:
    donor_id: str
    blood_group: str
    distance_km: float
    days_since_last_donation: int | None
    historical_response_rate: float
    predicted_response_prob: float | None
    total_score: float
    factors: list[ScoreFactor]


def _response_rate(accepted: int, total: int) -> float:
    # Laplace smoothing: new donors aren't pinned to 0/1 by tiny samples.
    return (accepted + 1) / (total + 2)


def score_candidate(c: Candidate, requested_group: str, lat: float, lng: float, radius_km: float) -> ScoredDonor:
    distance = haversine_km(lat, lng, c.lat, c.lng)
    distance_score = max(0.0, 1.0 - distance / radius_km)

    if c.days_since_last_donation is None:
        recency_score = 0.7  # never donated: fully rested, unknown reliability
    else:
        recency_score = min(1.0, c.days_since_last_donation / 180.0)

    rate = _response_rate(c.accepted_alerts, c.total_alerts)
    exact = 1.0 if c.blood_group == requested_group else 0.0

    # AI-4 probability, when present, replaces the historical-rate term (richer signal)
    response_term = c.predicted_response_prob if c.predicted_response_prob is not None else rate

    total = (
        W_DISTANCE * distance_score
        + W_RECENCY * recency_score
        + W_RESPONSE_RATE * response_term
        + W_EXACT_MATCH * exact
    )

    factors = [
        ScoreFactor("distance", W_DISTANCE, round(distance_score, 3), f"{distance:.1f} km away"),
        ScoreFactor("recency", W_RECENCY, round(recency_score, 3),
                    "never donated" if c.days_since_last_donation is None
                    else f"{c.days_since_last_donation} days since last donation"),
        ScoreFactor("response", W_RESPONSE_RATE, round(response_term, 3),
                    f"AI prob {response_term:.0%}" if c.predicted_response_prob is not None
                    else f"{c.accepted_alerts}/{c.total_alerts} past alerts accepted"),
        ScoreFactor("exact_match", W_EXACT_MATCH, exact,
                    f"{c.blood_group} vs requested {requested_group}"),
    ]

    return ScoredDonor(
        donor_id=c.donor_id,
        blood_group=c.blood_group,
        distance_km=round(distance, 1),
        days_since_last_donation=c.days_since_last_donation,
        historical_response_rate=round(rate, 3),
        predicted_response_prob=c.predicted_response_prob,
        total_score=round(total, 3),
        factors=factors,
    )


def rank_donors(
    candidates: list[Candidate],
    requested_group: str,
    lat: float,
    lng: float,
    radius_km: float,
    limit: int,
) -> list[ScoredDonor]:
    compatible = set(COMPATIBLE_DONORS[requested_group])
    scored = [
        score_candidate(c, requested_group, lat, lng, radius_km)
        for c in candidates
        if c.blood_group in compatible
    ]
    scored = [s for s in scored if s.distance_km <= radius_km]
    scored.sort(key=lambda s: s.total_score, reverse=True)
    return scored[:limit]
