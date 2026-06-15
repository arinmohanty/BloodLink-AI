"""AI-5 — Smart campaign generator.

Turns a shortage signal into ready-to-send, channel-appropriate copy plus a
targeted audience definition. Deterministic template + slot-filling (no LLM
dependency, so it runs offline); the audience is the structured query the backend
runs against its donor table — compatible ∧ eligible ∧ in-radius ∧ high response
probability (AI-4).

A production upgrade swaps the template step for an LLM call; the audience logic
and the review-before-send workflow stay identical.
"""
from __future__ import annotations

from dataclasses import dataclass, field

from app.domain import COMPATIBLE_DONORS

SMS_LIMIT = 160


@dataclass
class AudienceCriteria:
    compatible_groups: list[str]
    city: str | None
    radius_km: float
    min_response_prob: float
    not_donated_within_days: int = 90  # only eligible donors

    def to_dict(self) -> dict:
        return {
            "compatibleGroups": self.compatible_groups,
            "city": self.city,
            "radiusKm": self.radius_km,
            "minResponseProb": self.min_response_prob,
            "notDonatedWithinDays": self.not_donated_within_days,
        }


@dataclass
class GeneratedCampaign:
    channel: str           # SMS | EMAIL | PUSH
    subject: str | None
    content: str
    audience: AudienceCriteria
    rationale: str
    warnings: list[str] = field(default_factory=list)


def _urgency_phrase(risk: str) -> str:
    return {
        "CRITICAL": "Urgent need",
        "HIGH": "Help needed",
        "MEDIUM": "Donors wanted",
        "LOW": "Donate soon",
    }.get(risk, "Donors wanted")


def generate(
    blood_group: str,
    risk: str,
    city: str | None,
    channel: str = "SMS",
    radius_km: float = 25.0,
    days_until_shortage: int | None = None,
) -> GeneratedCampaign:
    place = f" in {city}" if city else " in your area"
    urgency = _urgency_phrase(risk)
    timeframe = f" within {days_until_shortage} days" if days_until_shortage else ""

    audience = AudienceCriteria(
        compatible_groups=COMPATIBLE_DONORS[blood_group],
        city=city,
        radius_km=radius_km,
        # critical shortages widen the net; calmer ones target the most likely responders
        min_response_prob=0.25 if risk in ("CRITICAL", "HIGH") else 0.45,
    )

    warnings: list[str] = []

    if channel == "SMS":
        content = (f"{urgency}: {blood_group} blood{place}{timeframe}. "
                   f"If eligible, please donate. Reply or open BloodLink to respond. Thank you!")
        if len(content) > SMS_LIMIT:
            content = f"{urgency}: {blood_group} blood needed{place}. Open BloodLink to help."
            warnings.append("trimmed to fit 160-char SMS limit")
        subject = None
    elif channel == "EMAIL":
        subject = f"{urgency}: {blood_group} donors needed{place}"
        content = (
            f"Dear donor,\n\n"
            f"{blood_group}-compatible blood is running low{place}{timeframe}. "
            f"You're receiving this because you're an eligible, nearby donor.\n\n"
            f"If you're feeling well and able, please consider donating this week — "
            f"a single donation can help up to three patients.\n\n"
            f"Open BloodLink to find the nearest camp or blood bank.\n\n"
            f"With gratitude,\nThe BloodLink AI team"
        )
    else:  # PUSH
        subject = f"{blood_group} donors needed{place}"
        content = f"{urgency}: {blood_group} blood is low{place}. Tap to help — you could save a life."

    rationale = (
        f"Targeting {len(audience.compatible_groups)} compatible group(s) "
        f"({', '.join(audience.compatible_groups)}) within {radius_km:.0f} km"
        f"{place}, restricted to eligible donors with predicted response probability "
        f"≥ {audience.min_response_prob:.0%}. Channel '{channel}' chosen by the operator."
    )

    return GeneratedCampaign(
        channel=channel, subject=subject, content=content,
        audience=audience, rationale=rationale, warnings=warnings,
    )
