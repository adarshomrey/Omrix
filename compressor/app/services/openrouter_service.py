import os
import time
import logging
import httpx

logger = logging.getLogger("omrix.openrouter_service")

API_URL = "https://openrouter.ai/api/v1/chat/completions"
DEFAULT_MODEL = "nvidia/nemotron-3.5-lightning:free"

MAX_RETRIES = 2
RETRY_DELAY_SECONDS = 2
TIMEOUT_SECONDS = 60


def generate_openrouter(prompt: str) -> str:
    """
    Prompt OpenRouter ko bhejta hai aur text response return karta hai.
    Temporary failures par automatic retry karta hai.
    """
    api_key = os.environ.get("OPENROUTER_API_KEY")
    model = os.environ.get("OPENROUTER_MODEL", DEFAULT_MODEL)

    if not api_key:
        raise ValueError("OPENROUTER_API_KEY environment variable set nahi hai")

    headers = {
        "Authorization": f"Bearer {api_key}",
        "Content-Type": "application/json",
    }
    payload = {
        "model": model,
        "messages": [{"role": "user", "content": prompt}],
    }

    last_error = None

    for attempt in range(1, MAX_RETRIES + 2):
        try:
            response = httpx.post(
                API_URL, headers=headers, json=payload, timeout=TIMEOUT_SECONDS
            )
            response.raise_for_status()
            data = response.json()
            text = data["choices"][0]["message"].get("content")

            if not text or not text.strip():
                raise ValueError("OpenRouter ne empty response diya")

            if attempt > 1:
                logger.info(f"OpenRouter call succeeded on attempt {attempt}")
            return text

        except Exception as e:
            last_error = e
            logger.error(
                f"OpenRouter call failed on attempt {attempt}/{MAX_RETRIES + 1}: "
                f"{type(e).__name__}: {e}"
            )
            if attempt <= MAX_RETRIES:
                time.sleep(RETRY_DELAY_SECONDS)
            else:
                raise RuntimeError(
                    f"OpenRouter API failed after {attempt} attempts: {last_error}"
                ) from last_error