"""
Femora - PCOS prediction (router, v3)

This router only does ONE job: turn answers into a model score.
Safety rules (red flags, "unclear" band, saving history) live in Spring Boot.
"""
from pathlib import Path

import json
import math
from fastapi import APIRouter, HTTPException
from pydantic import BaseModel, Field, StrictBool, ConfigDict

BASE = Path(__file__).parent
model = json.loads((BASE / "pcos_candidate.json").read_text(encoding="utf-8"))
FEATURES = model["features"]
assert FEATURES == ["age", "bmi", "irregular_cycle", "weight_gain", "hair_growth", "skin_darkening", "hair_loss", "pimples"]
assert model["model_version"] == "pcos-lr-v4-candidate" and model["classes"] == [0, 1]
assert all(len(model[k]) == 8 and all(math.isfinite(v) for v in model[k]) for k in ("mean", "scale", "coefficients"))
assert all(v > 0 for v in model["scale"]) and math.isfinite(model["intercept"])

# The training data only covers these ages, so we tell the caller when a
# user is outside the range instead of silently guessing.
TRAIN_AGE_MIN, TRAIN_AGE_MAX = 20, 48

router = APIRouter()


class PcosInput(BaseModel):
    model_config = ConfigDict(extra="forbid", allow_inf_nan=False)
    age: int = Field(ge=10, le=80)
    height_cm: float = Field(ge=100, le=220)
    weight_kg: float = Field(ge=25, le=200)
    irregular_cycle: StrictBool
    weight_gain: StrictBool  # unexplained / recent weight gain
    hair_growth: StrictBool  # excess hair on face / chest / back
    skin_darkening: StrictBool  # dark patches on neck, underarms, groin
    hair_loss: StrictBool  # scalp hair thinning
    pimples: StrictBool  # acne / pimples


@router.get("/health")
def health():
    return {"status": "ok", "model_version": model["model_version"]}


@router.post("/predict")
def predict(body: PcosInput):
    if not TRAIN_AGE_MIN <= body.age <= TRAIN_AGE_MAX:
        raise HTTPException(422, "Age outside research range")
    bmi = body.weight_kg / (body.height_cm / 100) ** 2

    row = {
        "age": body.age,
        "bmi": bmi,
        "irregular_cycle": int(body.irregular_cycle),
        "weight_gain": int(body.weight_gain),
        "hair_growth": int(body.hair_growth),
        "skin_darkening": int(body.skin_darkening),
        "hair_loss": int(body.hair_loss),
        "pimples": int(body.pimples),
    }
    logit = model["intercept"] + sum((row[f] - mu) / sd * coef for f, mu, sd, coef in zip(FEATURES, model["mean"], model["scale"], model["coefficients"]))
    prob = 1 / (1 + math.exp(-logit)) if logit >= 0 else math.exp(logit) / (1 + math.exp(logit))

    return {
        "pcos_probability": prob,
        "bmi": round(bmi, 1),
        "age_in_training_range": TRAIN_AGE_MIN <= body.age <= TRAIN_AGE_MAX,
        "model_version": "pcos-lr-v4-candidate",
    }