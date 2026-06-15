"""Minimal in-process model registry.

Tracks model name → version → metrics and which version is champion, persisting a
small JSON manifest. In production this mirrors the ai.model_versions table; here
it is the single source the /v1/models endpoint reports from.
"""
from __future__ import annotations

import json
import threading
from dataclasses import dataclass, field, asdict
from datetime import datetime, timezone
from pathlib import Path

MODEL_NAMES = [
    "DONOR_MATCHING", "DEMAND_PROPHET", "DEMAND_XGB",
    "SHORTAGE", "RESPONSE_PREDICTION", "CAMPAIGN_GEN", "CHATBOT",
]


@dataclass
class ModelVersion:
    model_name: str
    version: str
    trained_at: str = field(default_factory=lambda: datetime.now(timezone.utc).isoformat())
    metrics: dict = field(default_factory=dict)
    is_champion: bool = False


class ModelRegistry:
    def __init__(self, path: str | None = None) -> None:
        self._lock = threading.Lock()
        self._versions: list[ModelVersion] = []
        self._path = Path(path) / "registry.json" if path else None

    def register(self, model_name: str, version: str, metrics: dict, champion: bool = True) -> ModelVersion:
        with self._lock:
            mv = ModelVersion(model_name=model_name, version=version, metrics=metrics, is_champion=champion)
            if champion:
                for existing in self._versions:
                    if existing.model_name == model_name:
                        existing.is_champion = False
            self._versions.append(mv)
            self._persist()
            return mv

    def champion(self, model_name: str) -> ModelVersion | None:
        return next((v for v in self._versions if v.model_name == model_name and v.is_champion), None)

    def all(self) -> list[ModelVersion]:
        return list(self._versions)

    def _persist(self) -> None:
        if not self._path:
            return
        try:
            self._path.parent.mkdir(parents=True, exist_ok=True)
            self._path.write_text(json.dumps([asdict(v) for v in self._versions], indent=2))
        except OSError:
            pass  # registry persistence is best-effort


registry = ModelRegistry()
