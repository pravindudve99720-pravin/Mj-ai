# Jarvis AI backend

This service connects the Android Jarvis app to the OpenAI Responses API. The OpenAI key stays on the server, never in the Android APK or Git repository.

## Deploy on Render

1. Create a Render account and choose **New > Blueprint** for this GitHub repository (the root `render.yaml` defines the service).
2. When prompted, set `OPENAI_API_KEY` to an API key created in the OpenAI API dashboard. Do not commit the key or send it in chat.
3. Set `JARVIS_APP_TOKEN` to a long, random private value (at least 32 characters). Keep it secret.
4. Deploy the service and copy its HTTPS URL, for example `https://your-service.onrender.com`.
5. In the Jarvis Android app, tap **CONNECT AI BRAIN**, enter `https://your-service.onrender.com/chat`, and enter the exact same `JARVIS_APP_TOKEN` value.

The app sends `POST /chat` with JSON `{"message":"...","language":"hi-en"}` and receives `{"reply":"..."}`.

## Configuration

- `OPENAI_API_KEY` (required): set as a private environment variable in the hosting dashboard.
- `OPENAI_MODEL` (optional): defaults to `gpt-6.2-astra`.
- `JARVIS_APP_TOKEN` (required): shared secret checked on every app request.
- `GET /health` is a simple health check.

OpenAI API usage is billed separately from ChatGPT subscriptions. Set usage limits in the OpenAI API platform and monitor usage.
