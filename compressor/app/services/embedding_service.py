import os
import logging
from typing import List
from google import genai
from google.genai import types

logger = logging.getLogger("omrix.embedding_service")

# Environment variable se API key uthao (kabhi hardcode nahi karna)
_api_key = os.environ.get("GEMINI_API_KEY")
_client = genai.Client(api_key=_api_key)

EMBED_MODEL = "gemini-embedding-001"
VECTOR_DIM = 768  # MRL-truncated dimension — chhota rakha hai storage/speed ke liye


def text_to_vector(text: str, dim: int = VECTOR_DIM) -> List[float]:
    """
    Asli semantic embedding, Gemini ke multilingual model se.
    Hindi aur English mein pucha gaya same-meaning sawal
    vector space mein close aata hai — isliye caching cross-language
    kaam karta hai, sirf exact-word-matching nahi.
    """
    if not _api_key:
        raise ValueError("GEMINI_API_KEY environment variable set nahi hai")

    result = _client.models.embed_content(
        model=EMBED_MODEL,
        contents=text,
        config=types.EmbedContentConfig(output_dimensionality=dim),
    )
    return list(result.embeddings[0].values)