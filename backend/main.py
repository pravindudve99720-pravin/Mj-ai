import os
from fastapi import FastAPI, HTTPException, Header
from pydantic import BaseModel, Field
from openai import OpenAI

app = FastAPI(title="Jarvis AI Backend", version="1.0.0")
client = OpenAI(api_key=os.environ.get("OPENAI_API_KEY"))
MODEL = os.environ.get("OPENAI_MODEL", "gpt-6.2-astra")
APP_TOKEN = os.environ.get("JARVIS_APP_TOKEN", "")

class ChatRequest(BaseModel):
    message: str = Field(min_length=1, max_length=8000)
    language: str = Field(default="hi-en", max_length=16)

class ChatResponse(BaseModel):
    reply: str

@app.get("/health")
def health():
    return {"status": "ok", "service": "jarvis-ai"}

@app.post("/chat", response_model=ChatResponse)
def chat(body: ChatRequest, x_jarvis_token: str = Header(default="")):
    expected_token = os.environ.get("JARVIS_APP_TOKEN", "")
    if not expected_token or x_jarvis_token != expected_token:
        raise HTTPException(status_code=401, detail="Invalid app token")
    if not os.environ.get("OPENAI_API_KEY"):
        raise HTTPException(status_code=503, detail="Server AI key is not configured")
    try:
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
