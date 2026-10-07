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

# Pehla provider fail ho to ye try hoga
FALLBACK_FOR_GEMINI = "or-apodex"
FALLBACK_FOR_OPENROUTER = "gemini"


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


def _call(prompt: str, provider: str) -> str:
    if provider == "gemini":
        return generate_gemini(prompt)
    if provider in MODELS:
        return generate_openrouter(prompt, provider)
    raise ValueError(
        f"Unknown provider '{provider}'. Supported: {', '.join(SUPPORTED_PROVIDERS)}"
    )


def generate_with_fallback(prompt: str, provider: str = "gemini") -> tuple[str, str]:
    """
    Chune hue provider ko try karta hai. Fail ho to fallback provider try karta hai.
    Returns (response_text, provider_jo_asal_mein_chala).
    """
    provider = (provider or "gemini").lower()

    if provider not in SUPPORTED_PROVIDERS:
        raise ValueError(
            f"Unknown provider '{provider}'. Supported: {', '.join(SUPPORTED_PROVIDERS)}"
        )

    try:
        return _call(prompt, provider), provider
    except Exception as primary_error:
        fallback = (
            FALLBACK_FOR_GEMINI if provider == "gemini" else FALLBACK_FOR_OPENROUTER
        )
        if fallback == provider:
            raise
        logger.warning(
            f"{provider} failed ({type(primary_error).__name__}), "
            f"falling back to {fallback}"
        )
        try:
            return _call(prompt, fallback), fallback
        except Exception as fallback_error:
            raise RuntimeError(
                f"Both {provider} and {fallback} failed. "
                f"{provider}: {primary_error} | {fallback}: {fallback_error}"
            ) from fallback_error


def generate_response(prompt: str, provider: str = "gemini") -> str:
    """Purana interface (sirf text), taaki baaki code na toote."""
    text, _ = generate_with_fallback(prompt, provider)
    return text