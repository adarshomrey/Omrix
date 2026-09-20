from fastapi import APIRouter

from app.models.compress_models import CompressRequest, CompressResponse
from app.services.compression_service import compress_prompt
from app.services.token_service import count_tokens

router = APIRouter()


@router.post("/compress", response_model=CompressResponse)
def compress(request: CompressRequest):
    original_tokens = count_tokens(request.prompt)
    compressed_text = compress_prompt(request.prompt)
    compressed_tokens = count_tokens(compressed_text)

    return CompressResponse(
        compressed=compressed_text,
        original_tokens=original_tokens,
        compressed_tokens=compressed_tokens,
    )