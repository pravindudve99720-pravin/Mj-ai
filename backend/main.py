import os
import logging
from datetime import datetime, timezone
from fastapi import FastAPI, HTTPException, Header, Query
from pydantic import BaseModel, Field
from openai import OpenAI
import yfinance as yf

app = FastAPI(title="Jarvis AI Backend", version="1.3.0")\n\nfrom trader_skills import router as trader_router\napp.include_router(trader_router)
MODEL = os.environ.get("OPENAI_MODEL", "gpt-6.2-astra")


class ChatRequest(BaseModel):
    message: str = Field(min_length=1, max_length=8000)
    language: str = Field(default="hi-en", max_length=16)


class ChatResponse(BaseModel):
    reply: str


def require_token(token: str):
    expected = os.environ.get("JARVIS_APP_TOKEN", "")
    if not expected or token != expected:
        raise HTTPException(status_code=401, detail="Invalid app token")


def yahoo_symbol(symbol: str, exchange: str) -> str:
    clean = "".join(c for c in symbol.upper().strip() if c.isalnum() or c in ".-_")
    if not clean:
        raise HTTPException(status_code=400, detail="Invalid symbol")
    if exchange.lower() == "india" and not clean.endswith((".NS", ".BO")):
        return clean + ".NS"
    return clean


@app.get("/health")
def health():
    return {"status": "ok", "service": "jarvis-ai", "version": "1.3.0"}




@app.get("/market/quote")
def market_quote(
    symbol: str = Query(min_length=1, max_length=24),
    exchange: str = Query(default="india", pattern="^(india|us)$"),
    x_jarvis_token: str = Header(default=""),
):
    require_token(x_jarvis_token)
    ticker_symbol = yahoo_symbol(symbol, exchange)
    try:
        ticker = yf.Ticker(ticker_symbol)
        info = ticker.fast_info
        price = info.get("last_price")
        previous = info.get("previous_close")
        if price is None:
            history = ticker.history(period="5d", interval="1d")
            if history.empty:
                raise HTTPException(status_code=404, detail="No quote found for this symbol")
            price = float(history["Close"].dropna().iloc[-1])
            previous = float(history["Close"].dropna().iloc[-2]) if len(history["Close"].dropna()) > 1 else None
        change = float(price - previous) if previous is not None else None
        change_pct = (change / float(previous) * 100) if change is not None and previous else None
        return {
            "symbol": ticker_symbol,
            "exchange": exchange.upper(),
            "price": float(price),
            "previous_close": float(previous) if previous is not None else None,
            "change": change,
            "change_percent": change_pct,
            "currency": info.get("currency"),
            "day_high": info.get("day_high"),
            "day_low": info.get("day_low"),
            "volume": info.get("three_month_average_volume"),
            "provider": "Yahoo Finance via yfinance",
            "retrieved_at": datetime.now(timezone.utc).isoformat(),
            "delay_notice": "Market data may be delayed; verify with your broker before trading."
        }
    except HTTPException:
        raise
    except Exception:
        raise HTTPException(status_code=502, detail="Market quote provider unavailable")


@app.get("/market/options")
def market_options(
    symbol: str = Query(min_length=1, max_length=24),
    exchange: str = Query(default="us", pattern="^(india|us)$"),
    x_jarvis_token: str = Header(default=""),
):
    require_token(x_jarvis_token)
    ticker_symbol = yahoo_symbol(symbol, exchange)
    try:
        ticker = yf.Ticker(ticker_symbol)
        expiries = list(ticker.options)
        if not expiries:
            raise HTTPException(status_code=404, detail="No listed options found")
        expiry = expiries[0]
        chain = ticker.option_chain(expiry)
        def rows(frame):
            result = []
            for _, row in frame.head(20).iterrows():
                item = {}
                for key in ("contractSymbol", "strike", "lastPrice", "bid", "ask", "volume", "openInterest", "impliedVolatility"):
                    value = row.get(key)
                    if hasattr(value, "item"):
                        value = value.item()
                    if value is None or (isinstance(value, float) and value != value):
                        value = None
                    item[key] = value
                result.append(item)
            return result
        return {
            "symbol": ticker_symbol,
            "expiry": expiry,
            "available_expiries": expiries,
            "calls": rows(chain.calls),
            "puts": rows(chain.puts),
            "provider": "Yahoo Finance via yfinance",
            "delay_notice": "Free Yahoo Finance options data may be delayed or unavailable for some symbols, especially Indian NSE contracts; this is not an execution quote."
        }
    except HTTPException:
        raise
    except Exception:
        raise HTTPException(status_code=502, detail="Options provider unavailable")


@app.post("/chat", response_model=ChatResponse)
def chat(body: ChatRequest, x_jarvis_token: str = Header(default="")):
    require_token(x_jarvis_token)
    if not os.environ.get("OPENAI_API_KEY"):
        raise HTTPException(status_code=503, detail="Server AI key is not configured")
    try:
        client = OpenAI(api_key=os.environ["OPENAI_API_KEY"])
        response = client.responses.create(
            model=MODEL,
            instructions=(
                "You are Jarvis, a helpful personal voice assistant. "
                "Reply naturally and concisely. Understand Hindi, Hinglish and English. "
                "Reply in the language used by the user. "
                "Do not claim to have performed phone actions; the Android app handles "
                "phone actions separately and asks the user to confirm sensitive actions. "
                "For NSE/Indian trading requests, act as a cautious trading assistant: use the /trader/plan endpoint only when exact entry, stop, target and capital are supplied; distinguish paper plans from live quotes; never invent scanner results or prices. " \n                "Live broker execution is not connected. " \n                "For financial topics, provide educational analysis, explain uncertainty "
                "and risks, and never promise returns or invent live prices. "
                "If current market data is not supplied, clearly say you do not have live quotes."
            ),
            input=body.message,
        )
        answer = (response.output_text or "").strip()
        if not answer:
            raise HTTPException(status_code=502, detail="AI returned an empty response")
        return ChatResponse(reply=answer)
    except HTTPException:
        raise
    except Exception as exc:
        # Log only safe diagnostic metadata; never log API keys or request headers.
        logging.error(
            "OpenAI request failed: %s status=%s code=%s",
            type(exc).__name__,
            getattr(exc, "status_code", None),
            getattr(exc, "code", None),
        )
        raise HTTPException(status_code=502, detail="AI service request failed")
