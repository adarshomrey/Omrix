import os
from google import genai

# Environment variable se API key uthao (kabhi hardcode nahi karna)
_api_key = os.environ.get("GEMINI_API_KEY")
_client = genai.Client(api_key=_api_key)

MODEL_NAME = "gemini-3.5-flash-lite"

def generate_response(prompt: str) -> str:
    """
    Compressed prompt Gemini ko bhejta hai aur uska text response return karta hai.
    """
    if not _api_key:
        raise ValueError("GEMINI_API_KEY environment variable set nahi hai")

    response = _client.models.generate_content(
        model=MODEL_NAME,
        contents=prompt,
    )
    return response.text