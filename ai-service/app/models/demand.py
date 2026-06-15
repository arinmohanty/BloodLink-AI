"""AI-2 — Blood demand prediction.

Two models on the same weekly-aggregated series, compared by backtest:
  * Prophet  — additive trend + weekly/yearly seasonality (champion when available)
  * XGBoost  — gradient boosting on calendar + lag features (always-available challenger)

Prophet is imported lazily and guarded: if it isn't installed the service still
forecasts with XGBoost and reports it as champion, so the module always loads
(important for the offline/dev environment). MAPE on a holdout decides the champion.
"""
from __future__ import annotations

from dataclasses import dataclass

import numpy as np
import pandas as pd


@dataclass
class ForecastPoint:
    period_start: str  # ISO date (week start)
    predicted_units: float
    lower_bound: float
    upper_bound: float


@dataclass
class ModelForecast:
    model: str           # DEMAND_PROPHET | DEMAND_XGB
    horizon: str         # WEEKLY | MONTHLY | QUARTERLY
    points: list[ForecastPoint]
    mape: float | None   # backtest accuracy on holdout (lower is better)


def _weekly(series: pd.DataFrame) -> pd.DataFrame:
    """Aggregate a daily (date, units) frame to weekly totals indexed by week start."""
    s = series.copy()
    s["date"] = pd.to_datetime(s["date"])
    weekly = (s.set_index("date").resample("W-MON")["units"].sum().reset_index())
    weekly.columns = ["ds", "y"]
    return weekly


def _mape(actual: np.ndarray, predicted: np.ndarray) -> float:
    mask = actual > 0
    if not mask.any():
        return float("nan")
    return float(np.mean(np.abs((actual[mask] - predicted[mask]) / actual[mask])))


# --------------------------------------------------------------------------- XGBoost

def _xgb_features(ds: pd.Series, y: pd.Series | None = None) -> pd.DataFrame:
    df = pd.DataFrame({"ds": pd.to_datetime(ds)})
    df["weekofyear"] = df["ds"].dt.isocalendar().week.astype(int)
    df["month"] = df["ds"].dt.month
    df["t"] = np.arange(len(df))
    df["sin_year"] = np.sin(2 * np.pi * df["weekofyear"] / 52.0)
    df["cos_year"] = np.cos(2 * np.pi * df["weekofyear"] / 52.0)
    if y is not None:
        df["y"] = y.values
        for lag in (1, 2, 4):
            df[f"lag_{lag}"] = df["y"].shift(lag)
    return df


def _xgb_forecast(weekly: pd.DataFrame, periods: int) -> tuple[list[ForecastPoint], float | None]:
    import xgboost as xgb

    feat_cols = ["weekofyear", "month", "t", "sin_year", "cos_year", "lag_1", "lag_2", "lag_4"]
    train = _xgb_features(weekly["ds"], weekly["y"]).dropna()
    if len(train) < 8:
        return [], None

    # backtest: last 20% as holdout
    split = max(4, int(len(train) * 0.8))
    tr, ho = train.iloc[:split], train.iloc[split:]
    model = xgb.XGBRegressor(n_estimators=200, max_depth=3, learning_rate=0.06,
                             subsample=0.9, objective="reg:squarederror", verbosity=0)
    model.fit(tr[feat_cols], tr["y"])
    mape = _mape(ho["y"].to_numpy(), model.predict(ho[feat_cols])) if len(ho) else None

    # refit on all data, then roll forward feeding predictions back as lags
    model.fit(train[feat_cols], train["y"])
    history = weekly.copy()
    resid = float(np.std(train["y"] - model.predict(train[feat_cols]))) or 1.0
    points: list[ForecastPoint] = []
    last = weekly["ds"].max()
    for i in range(1, periods + 1):
        nxt = last + pd.Timedelta(weeks=i)
        f = _xgb_features(pd.Series([nxt]))
        ys = history["y"].to_numpy()
        f["lag_1"] = ys[-1]; f["lag_2"] = ys[-2] if len(ys) > 1 else ys[-1]
        f["lag_4"] = ys[-4] if len(ys) > 3 else ys[-1]
        f["t"] = len(history)
        yhat = float(model.predict(f[feat_cols])[0])
        yhat = max(0.0, yhat)
        points.append(ForecastPoint(nxt.date().isoformat(), round(yhat, 1),
                                    round(max(0.0, yhat - 1.96 * resid), 1),
                                    round(yhat + 1.96 * resid, 1)))
        history = pd.concat([history, pd.DataFrame({"ds": [nxt], "y": [yhat]})], ignore_index=True)
    return points, mape


# --------------------------------------------------------------------------- Prophet

def _prophet_forecast(weekly: pd.DataFrame, periods: int) -> tuple[list[ForecastPoint], float | None] | None:
    try:
        from prophet import Prophet
    except Exception:
        return None  # not installed → caller falls back to XGBoost

    if len(weekly) < 10:
        return None

    def fit_predict(train: pd.DataFrame, future_periods: int):
        m = Prophet(weekly_seasonality=False, daily_seasonality=False,
                    yearly_seasonality=True, interval_width=0.8)
        m.fit(train)
        future = m.make_future_dataframe(periods=future_periods, freq="W-MON")
        return m.predict(future)

    split = max(6, int(len(weekly) * 0.8))
    tr, ho = weekly.iloc[:split], weekly.iloc[split:]
    mape = None
    if len(ho):
        fc = fit_predict(tr, len(ho))
        pred = fc.set_index("ds")["yhat"].reindex(ho["ds"]).to_numpy()
        mape = _mape(ho["y"].to_numpy(), pred)

    fc = fit_predict(weekly, periods).tail(periods)
    points = [
        ForecastPoint(row.ds.date().isoformat(), round(max(0.0, row.yhat), 1),
                      round(max(0.0, row.yhat_lower), 1), round(max(0.0, row.yhat_upper), 1))
        for row in fc.itertuples()
    ]
    return points, mape


# --------------------------------------------------------------------------- public API

_HORIZON_WEEKS = {"WEEKLY": 4, "MONTHLY": 12, "QUARTERLY": 26}


def forecast(daily_series: pd.DataFrame, horizon: str = "WEEKLY") -> dict:
    """Run both models, pick the champion by holdout MAPE, return both for the
    accuracy-comparison view (US-8.2)."""
    weekly = _weekly(daily_series)
    periods = _HORIZON_WEEKS.get(horizon, 4)

    results: list[ModelForecast] = []

    prophet = _prophet_forecast(weekly, periods)
    if prophet is not None:
        results.append(ModelForecast("DEMAND_PROPHET", horizon, prophet[0], prophet[1]))

    xgb_pts, xgb_mape = _xgb_forecast(weekly, periods)
    results.append(ModelForecast("DEMAND_XGB", horizon, xgb_pts, xgb_mape))

    # champion = lowest valid MAPE; Prophet wins ties (purpose-built for this)
    ranked = sorted(results, key=lambda r: (r.mape if r.mape is not None else 1e9))
    champion = ranked[0].model if ranked else "DEMAND_XGB"
    return {"champion": champion, "models": results}
