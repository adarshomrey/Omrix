from fastapi import APIRouter

from app.models.embed_models import EmbedRequest, EmbedResponse
from app.services.embedding_service import text_to_vector

router = APIRouter()


@router.post("/embed", response_model=EmbedResponse)
def embed(request: EmbedRequest):
    vector = text_to_vector(request.text)
    return EmbedResponse(vector=vector)