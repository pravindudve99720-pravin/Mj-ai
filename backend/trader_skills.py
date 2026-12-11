"""Safe, paper-only NSE trade planning helpers inspired by Indian Trader Skills.
No broker connectivity, market-data claims, or order placement is implemented here.
"""
from fastapi import APIRouter, Header, HTTPException
from pydantic import BaseModel, Field, model_validator
from typing import Literal

router = APIRouter(prefix="/trader", tags=["paper-trading"])

class TradePlanRequest(BaseModel):
    symbol: str = Field(min_length=1, max_length=24, pattern=r"^[A-Za-z0-9._-]+$")
    side: Literal["BUY", "SELL"]
    entry: float = Field(gt=0)
    stop_loss: float = Field(gt=0)
    target: float = Field(gt=0)
    capital: float = Field(gt=0)
    risk_percent: float = Field(default=1.0, gt=0, le=2.0)
    max_position_percent: float = Field(default=20.0, gt=0, le=100)

    @model_validator(mode="after")
    def validate_levels(self):
        if self.side == "BUY" and not self.stop_loss < self.entry < self.target:
            raise ValueError("BUY plan requires stop_loss < entry < target")
        if self.side == "SELL" and not self.target < self.entry < self.stop_loss:
            raise ValueError("SELL plan requires target < entry < stop_loss")
        return self

@router.get("/skills")
def trader_skills(x_jarvis_token: str = Header(default="")):
    _require_token(x_jarvis_token)
    return {
        "mode": "PAPER_ONLY",
        "skills": [
            {"name": "nse-scanner", "status": "framework_ready", "description": "NSE setup checklist; requires verified market data"},
            {"name": "nse-entry-exit", "status": "framework_ready", "description": "Entry, stop-loss and target planning"},
            {"name": "nse-budget", "status": "available", "description": "Risk-based quantity and position sizing"},
            {"name": "nse-risk", "status": "available", "description": "Risk/reward and max-loss checks"},
            {"name": "nse-broker", "status": "paper_only", "description": "No live broker orders or credentials connected"}
        ],
        "notice": "This is a Jarvis integration layer, not the external desk CLI. Live prices and execution are not connected."
    }

@router.post("/plan")
def paper_trade_plan(body: TradePlanRequest, x_jarvis_token: str = Header(default="")):
    _require_token(x_jarvis_token)
    per_share_risk = abs(body.entry - body.stop_loss)
    reward_per_share = abs(body.target - body.entry)
    if per_share_risk <= 0:
        raise HTTPException(status_code=422, detail="Entry and stop-loss must differ")
    risk_budget = body.capital * body.risk_percent / 100
    risk_quantity = int(risk_budget // per_share_risk)
    capital_quantity = int((body.capital * body.max_position_percent / 100) // body.entry)
    quantity = min(risk_quantity, capital_quantity)
    if quantity < 1:
        return {
            "mode": "PAPER_ONLY", "symbol": body.symbol.upper(), "side": body.side,
            "status": "REJECTED", "reason": "Risk and position limits allow less than one share",
            "risk_budget": round(risk_budget, 2)
        }
    max_loss = quantity * per_share_risk
    potential_gain = quantity * reward_per_share
    return {
        "mode": "PAPER_ONLY", "symbol": body.symbol.upper(), "side": body.side,
        "status": "PAPER_PLAN_ONLY", "quantity": quantity,
        "entry": body.entry, "stop_loss": body.stop_loss, "target": body.target,
        "position_value": round(quantity * body.entry, 2),
        "estimated_max_loss": round(max_loss, 2),
        "potential_gain_at_target": round(potential_gain, 2),
        "risk_reward": round(reward_per_share / per_share_risk, 2),
        "risk_budget": round(risk_budget, 2),
        "notice": "Educational paper plan only. No order was placed. Verify prices, lot sizes, liquidity, charges and broker rules independently."
    }

def _require_token(token: str):
    import os
    expected = os.environ.get("JARVIS_APP_TOKEN", "")
    if not expected or token != expected:
        raise HTTPException(status_code=401, detail="Invalid app token")
