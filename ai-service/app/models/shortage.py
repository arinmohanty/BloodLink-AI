"""AI-3 — Blood shortage forecasting.

Simulates inventory depletion against forecast demand, accounting for unit expiry,
to estimate days-until-shortage and a risk level per blood group. Built on top of
AI-2's demand forecast (US-8.3): forecast → simulate → alert + recommendation.
"""
from __future__ import annotations

from dataclasses import dataclass

from app.config import get_settings


@dataclass
class ShortageAssessment:
    blood_group: str
    component: str
    current_units: int
    days_until_shortage: int | None  # None = no shortage within the horizon
    risk_level: str                  # LOW | MEDIUM | HIGH | CRITICAL
    recommendation: str


def _risk(days: int | None) -> str:
    s = get_settings()
    if days is None:
        return "LOW"
    if days <= s.shortage_critical_days:
        return "CRITICAL"
    if days <= s.shortage_high_days:
        return "HIGH"
    if days <= s.shortage_medium_days:
        return "MEDIUM"
    return "LOW"


def _recommend(group: str, risk: str, days: int | None) -> str:
    if risk == "CRITICAL":
        return (f"{group} projected to run out in ~{days} days. Launch an urgent {group}-compatible "
                f"donor campaign now and request inter-bank transfer.")
    if risk == "HIGH":
        return f"{group} trending low (~{days} days cover). Schedule a targeted campaign this week."
    if risk == "MEDIUM":
        return f"{group} adequate for now (~{days} days). Monitor and pre-plan a camp."
    return f"{group} healthy. No action needed."


def assess(
    blood_group: str,
    component: str,
    current_units: int,
    daily_demand_forecast: list[float],
    expiring_per_day: list[int] | None = None,
    safety_floor: int = 2,
) -> ShortageAssessment:
    """Walk forward day by day: subtract forecast demand and same-day expiries from
    stock; the first day stock falls to/below the safety floor is the shortage day.

    daily_demand_forecast: expected units consumed each future day (from AI-2).
    expiring_per_day: units that expire (leave stock unused) each future day.
    """
    stock = current_units
    expiring = expiring_per_day or [0] * len(daily_demand_forecast)
    days_until: int | None = None

    for day, demand in enumerate(daily_demand_forecast, start=1):
        stock -= demand
        if day - 1 < len(expiring):
            stock -= expiring[day - 1]
        if stock <= safety_floor:
            days_until = day
            break

    risk = _risk(days_until)
    return ShortageAssessment(
        blood_group=blood_group,
        component=component,
        current_units=current_units,
        days_until_shortage=days_until,
        risk_level=risk,
        recommendation=_recommend(blood_group, risk, days_until),
    )


def weekly_forecast_to_daily(weekly_units: list[float]) -> list[float]:
    """Spread AI-2 weekly forecasts into a flat daily demand vector for the sim."""
    daily: list[float] = []
    for w in weekly_units:
        daily.extend([w / 7.0] * 7)
    return daily
