"""Service configuration (12-factor: everything from the environment)."""
from __future__ import annotations

from functools import lru_cache

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_prefix="AI_", extra="ignore")

    # Read-only access to the core schema for feature extraction; the service
    # writes only to the ai schema (architecture AD-4). Optional: when unset the
    # service runs on synthetic data alone (academic/demo mode).
    database_url: str | None = None

    # matching defaults
    default_search_radius_km: float = 50.0
    match_limit: int = 20

    # forecasting
    forecast_min_history_weeks: int = 12

    # shortage thresholds
    shortage_critical_days: int = 3
    shortage_high_days: int = 7
    shortage_medium_days: int = 14

    # synthetic data
    synthetic_seed: int = 42

    model_dir: str = "/app/models"


@lru_cache
def get_settings() -> Settings:
    return Settings()
