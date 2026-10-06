import os
import logging
from google import genai

logger = logging.getLogger("omrix.normalize_service")

_api_key = os.environ.get("GEMINI_API_KEY")
_client = genai.Client(api_key=_api_key)

MODEL_NAME = "gemini-3.5-flash-lite"

NORMALIZE_INSTRUCTION = (
    "Rewrite the following text as a short, canonical English question or "
    "statement that preserves its exact meaning. This is for matching similar "
    "queries, not for answering them. Output ONLY the rewritten text, nothing else — "
    "no quotes, no explanation.\n\nText: {text}"
)


def normalize_query(text: str) -> str:
    """
    Query ko ek canonical English form mein convert karta hai — taaki alag
    language/phrasing mein pucha gaya same-meaning sawal embedding ke
    through reliably match ho sake.
    """
    if not _api_key:
        raise ValueError("GEMINI_API_KEY environment variable set nahi hai")

    try:
        response = _client.models.generate_content(
            model=MODEL_NAME,
            contents=NORMALIZE_INSTRUCTION.format(text=text),
        )
        normalized = response.text.strip()
        return normalized if normalized else text
    except Exception as e:
        logger.error(f"Normalization failed: {type(e).__name__}: {e}")
        return text  # fallback: normalize fail ho to original text use karo, crash nahi