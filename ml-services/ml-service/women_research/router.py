import json
import math
import os
from pathlib import Path
from typing import Literal
from fastapi import APIRouter, HTTPException
from pydantic import BaseModel, ConfigDict

router = APIRouter()
MODELS = {n: json.loads((Path(__file__).parent / (n + ".json")).read_text()) for n in ("endometriosis", "period_pain")}

class ResearchInput(BaseModel):
    model_config = ConfigDict(extra="forbid")
    features: dict[str, int | float | None]

def enabled():
    return os.getenv("FEMORA_ENABLE_WOMEN_RESEARCH", "").lower() == "true"

@router.get("/health")
def health():
    return {"status": "research_only", "enabled": enabled(), "models": list(MODELS), "period_pain_encoding_verified": False}

@router.post("/{condition}/predict")
def predict(condition: Literal["endometriosis", "period_pain"], body: ResearchInput):
    if not enabled():
        raise HTTPException(403, "Research inference disabled")
    m = MODELS[condition]
    if set(body.features) != set(m["features"]):
        raise HTTPException(422, "Exact model feature names required")
    x = [body.features[k] for k in m["features"]]
    if any(v is None for v in x):
        raise HTTPException(422, "Complete research inputs required; unknown is not No")
    if any(not math.isfinite(v) for v in x):
        raise HTTPException(422, "Finite values required")
    if condition == "endometriosis":
        if any(v not in (0, 1) for v in x):
            raise HTTPException(422, "Binary dataset values required")
    else:
        # Raw dataset codes only. Do not map patient answers to these codes.
        if not (18 <= x[0] <= 45 and x[0] == int(x[0]) and 15.45 <= x[1] <= 60 and x[2] in (0,1) and x[3] in range(3,11) and x[4] in (1,2,3) and x[5] in (0,1) and all(v in (1,2) for v in x[6:])):
            raise HTTPException(422, "Outside supported research input bounds")
    z = m["intercept"] + sum(c * (v-a)/s for v,a,s,c in zip(x,m["mean"],m["scale"],m["coef"]))
    score = 1/(1+math.exp(-z)) if z >= 0 else math.exp(z)/(1+math.exp(z))
    return {"status":"research_only", "model_version":condition+"-lr10-v1", "research_score":score, "clinical_use":False}
