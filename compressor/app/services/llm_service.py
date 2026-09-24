import os
import time
import logging
from google import genai

logger = logging.getLogger("omrix.llm_service")

# Environment variable se API key uthao (kabhi hardcode nahi karna)
_api_key = os.environ.get("GEMINI_API_KEY")
_client = genai.Client(api_key=_api_key)

MODEL_NAME = "gemini-3.5-flash-lite"

MAX_RETRIES = 2
RETRY_DELAY_SECONDS = 2


def generate_response(prompt: str) -> str:
    """
    Compressed prompt Gemini ko bhejta hai aur uska text response return karta hai.
    Temporary/transient failures ke liye automatic retry karta hai.
    """
    if not _api_key:
        raise ValueError("GEMINI_API_KEY environment variable set nahi hai")

    last_error = None

    for attempt in range(1, MAX_RETRIES + 2):  # total attempts = 1 original + MAX_RETRIES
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
            logger.error(f"Gemini call failed on attempt {attempt}/{MAX_RETRIES + 1}: {type(e).__name__}: {e}")

            if attempt <= MAX_RETRIES:
                time.sleep(RETRY_DELAY_SECONDS)
            else:
                # Saare retries khatam ho gaye, ab fail hone do
                raise RuntimeError(f"Gemini API failed after {attempt} attempts: {last_error}") from last_error