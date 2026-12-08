import os
from datetime import datetime, timezone
from fastapi import FastAPI, HTTPException, Header, Query
from pydantic import BaseModel, Field
from openai import OpenAI
import yfinance as yf

app = FastAPI(title="Jarvis AI Backend", version="1.1.0")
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
    return {"status": "ok", "service": "jarvis-ai", "version": "1.1.0"}



def groww_request(path: str, params: dict | None = None):
    access_token = os.environ.get("GROWW_ACCESS_TOKEN", "").strip()
    if not access_token:
        raise HTTPException(status_code=503, detail="Groww API access token is not configured in Render (GROWW_ACCESS_TOKEN)")
    from urllib.parse import urlencode
    import urllib.request
    url = "https://api.groww.in" + path
    if params:
        url += "?" + urlencode(params)
    request = urllib.request.Request(url, headers={
        "Accept": "application/json",
        "Authorization": "Bearer " + access_token,
        "X-API-VERSION": "1.0",
    })
    try:
        with urllib.request.urlopen(request, timeout=20) as response:
            import json
            data = json.loads(response.read().decode("utf-8"))
    except Exception:
        raise HTTPException(status_code=502, detail="Groww API request failed; check token, subscription and instrument")
    if data.get("status") != "SUCCESS":
        raise HTTPException(status_code=502, detail="Groww API returned FAILURE")
    return data.get("payload", data)


def groww_nearest_expiry(exchange: str, underlying: str) -> str:
    import csv
    import io
    import urllib.request
    try:
        request = urllib.request.Request(
            "https://growwapi-assets.groww.in/instruments/instrument.csv",
            headers={"User-Agent": "JarvisAI/1.0"}
        )
        with urllib.request.urlopen(request, timeout=25) as response:
            rows = csv.DictReader(io.StringIO(response.read().decode("utf-8")))
            today = datetime.now().date()
            expiries = sorted({
                row.get("expiry_date", "")
                for row in rows
                if row.get("exchange") == exchange
                and row.get("segment") == "FNO"
                and (row.get("underlying_symbol") or "").upper() == underlying.upper()
                and row.get("expiry_date")
                and row.get("expiry_date") >= today.isoformat()
            })
        if not expiries:
            raise HTTPException(status_code=404, detail="No upcoming Groww F&O expiry found for this underlying")
        return expiries[0]
    except HTTPException:
        raise
    except Exception:
        raise HTTPException(status_code=502, detail="Could not load Groww instrument expiry list")


def groww_options_payload(exchange: str, underlying: str, expiry_date: str):
    from urllib.parse import quote
    payload = groww_request(
        "/v1/option-chain/exchange/" + quote(exchange, safe="") +
        "/underlying/" + quote(underlying, safe=""),
        {"expiry_date": expiry_date}
    )
    strikes = payload.get("strikes", {})
    calls, puts = [], []
    if isinstance(strikes, dict):
        for strike, contracts in strikes.items():
            if not isinstance(contracts, dict):
                continue
            for side, target in (("CE", calls), ("PE", puts)):
                contract = contracts.get(side)
                if isinstance(contract, dict):
                    target.append({"strike": strike, **contract})
    return {
        "symbol": underlying,
        "expiry": expiry_date,
        "underlying_ltp": payload.get("underlying_ltp"),
        "calls": calls,
        "puts": puts,
        "provider": "Groww Trading API",
        "delay_notice": "Groww API live F&O data; verify the latest quote in Groww before trading."
    }


@app.get("/market/quote")
def market_quote(
    symbol: str = Query(min_length=1, max_length=24),
    exchange: str = Query(default="india", pattern="^(india|us)$"),
    x_jarvis_token: str = Header(default=""),
):
    require_token(x_jarvis_token)
    if exchange.lower() == "india":
        payload = groww_request("/v1/live-data/quote", {"exchange": "NSE", "segment": "CASH", "trading_symbol": symbol.upper()})
        return {
            "symbol": symbol.upper(),
            "exchange": "NSE",
            "price": payload.get("last_price", payload.get("price")),
            "previous_close": payload.get("close"),
            "change": payload.get("day_change"),
            "change_percent": payload.get("day_change_perc"),
            "currency": "INR",
            "day_high": payload.get("high"),
            "day_low": payload.get("low"),
            "volume": payload.get("volume"),
            "open_interest": payload.get("open_interest"),
            "provider": "Groww Trading API",
            "retrieved_at": datetime.now(timezone.utc).isoformat(),
            "delay_notice": "Groww live market data; verify the quote in Groww before trading."
        }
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
    if exchange.lower() == "india":
        expiry = Query  # placeholder removed below
        expiry_date = None
        nearest = groww_nearest_expiry("NSE", symbol.upper())
        return groww_options_payload("NSE", symbol.upper(), nearest)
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
            "delay_notice": "Options data may be delayed and is not an execution quote."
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
                "For financial topics, provide educational analysis, explain uncertainty "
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
    except Exception:
        raise HTTPException(status_code=502, detail="AI service request failed")
