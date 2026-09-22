import hashlib
import math
import re
from typing import List

VECTOR_DIM = 128


def _stable_hash(word: str, dim: int) -> int:
    """A deterministic hash so the same word always maps to the same bucket."""
    digest = hashlib.md5(word.encode("utf-8")).hexdigest()
    return int(digest, 16) % dim


def text_to_vector(text: str, dim: int = VECTOR_DIM) -> List[float]:
    """
    Lightweight 'bag of words' embedding using the hashing trick.
    Not as accurate as a real ML embedding model, but free, offline,
    and good enough to detect near-duplicate / very similar prompts.
    """
    words = re.findall(r"[a-zA-Z0-9]+", text.lower())
    vector = [0.0] * dim

    for word in words:
        bucket = _stable_hash(word, dim)
        vector[bucket] += 1.0

    # Normalize to unit length so cosine similarity behaves consistently
    magnitude = math.sqrt(sum(v * v for v in vector))
    if magnitude > 0:
        vector = [v / magnitude for v in vector]

    return vector