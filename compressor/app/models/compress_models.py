from pydantic import BaseModel


class CompressRequest(BaseModel):
    prompt: str


class CompressResponse(BaseModel):
    compressed: str
    original_tokens: int
    compressed_tokens: int