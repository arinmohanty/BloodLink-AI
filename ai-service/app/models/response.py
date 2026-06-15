"""AI-4 — Donor response prediction.

An XGBoost classifier estimating P(a donor accepts an emergency alert), trained on
the (synthetic, but learnable) alert history. The probability feeds AI-1's ranking
(replacing the historical-rate term) and the campaign audience filter (AI-5).

Features are all observable at inference time:
  * distance_km                — alert distance
  * days_since_last_donation   — recency / eligibility proximity
  * prior_donations            — lifetime donation frequency
  * engagement_score           — platform-derived donor engagement (the generator's
                                 latent "reliability"); in production this is a
                                 computed feature, not a hidden label.

Reports holdout AUC (target ≥ 0.75, US-8.4). Trains lazily and caches the model.
"""
from __future__ import annotations

import threading
from dataclasses import dataclass

import numpy as np
import pandas as pd

FEATURES = ["distance_km", "days_since_last_donation", "prior_donations", "engagement_score"]


@dataclass
class ResponsePrediction:
    probability: float
    confidence: float   # distance from 0.5, scaled to [0,1]


class ResponseModel:
    def __init__(self) -> None:
        self._lock = threading.Lock()
        self._model = None
        self._auc: float | None = None
        self._version = "v1.0"

    @property
    def auc(self) -> float | None:
        return self._auc

    @property
    def version(self) -> str:
        return self._version

    def train(self, alerts: pd.DataFrame) -> float:
        """Fit on the alert history; returns holdout AUC. Idempotent-ish: retrains."""
        import xgboost as xgb
        from sklearn.model_selection import train_test_split
        from sklearn.metrics import roc_auc_score

        df = alerts.rename(columns={"reliability": "engagement_score"}).copy()
        X = df[FEATURES]
        y = df["accepted"].astype(int)
        X_tr, X_te, y_tr, y_te = train_test_split(X, y, test_size=0.25, random_state=42, stratify=y)

        model = xgb.XGBClassifier(
            n_estimators=300, max_depth=4, learning_rate=0.05, subsample=0.9,
            colsample_bytree=0.9, eval_metric="logloss", verbosity=0,
        )
        model.fit(X_tr, y_tr)
        auc = float(roc_auc_score(y_te, model.predict_proba(X_te)[:, 1]))

        with self._lock:
            self._model = model
            self._auc = auc
        return auc

    def ensure_trained(self, alerts: pd.DataFrame) -> None:
        if self._model is None:
            self.train(alerts)

    def predict(self, distance_km: float, days_since_last_donation: int | None,
                prior_donations: int, engagement_score: float) -> ResponsePrediction:
        if self._model is None:
            raise RuntimeError("ResponseModel not trained")
        days = 365 if days_since_last_donation is None else days_since_last_donation
        row = pd.DataFrame([[distance_km, days, prior_donations, engagement_score]], columns=FEATURES)
        p = float(self._model.predict_proba(row)[:, 1][0])
        confidence = float(min(1.0, abs(p - 0.5) * 2))
        return ResponsePrediction(probability=round(p, 3), confidence=round(confidence, 3))


response_model = ResponseModel()
