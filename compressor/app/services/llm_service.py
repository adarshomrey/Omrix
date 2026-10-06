import os
import time
import logging
from google import genai

from app.services.openrouter_service import generate_openrouter, MODELS

logger = logging.getLogger("omrix.llm_service")

_api_key = os.environ.get("GEMINI_API_KEY")
_client = genai.Client(api_key=_api_key)

MODEL_NAME = "gemini-3.5-flash-lite"

MAX_RETRIES = 2
RETRY_DELAY_SECONDS = 2

SUPPORTED_PROVIDERS = ("gemini",) + tuple(MODELS.keys())


def generate_gemini(prompt: str) -> str:
    if not _api_key:
        raise ValueError("GEMINI_API_KEY environment variable set nahi hai")

    last_error = None

    for attempt in range(1, MAX_RETRIES + 2):
        try:
            response = _client.models.generate_content(
                model=MODEL_NAME,
                contents=prompt,
            )
            if attempt > 1:
                logger.info(f"Gemini call succeeded on attempt {attempt}")
            return response.text

        except Exception as e:
            last_error = e
            logger.error(
                f"Gemini call failed on attempt {attempt}/{MAX_RETRIES + 1}: "
                f"{type(e).__name__}: {e}"
            )

            if attempt <= MAX_RETRIES:
                time.sleep(RETRY_DELAY_SECONDS)
            else:
                raise RuntimeError(
                    f"Gemini API failed after {attempt} attempts: {last_error}"
                ) from last_error


def generate_response(prompt: str, provider: str = "gemini") -> str:
    provider = (provider or "gemini").lower()

    if provider == "gemini":
        return generate_gemini(prompt)
    if provider in MODELS:
        return generate_openrouter(prompt, provider)

    raise ValueError(
        f"Unknown provider '{provider}'. Supported: {', '.join(SUPPORTED_PROVIDERS)}"
    )