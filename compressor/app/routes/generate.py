from typing import Optional

from fastapi import APIRouter, HTTPException
from pydantic import BaseModel
from app.services.llm_service import generate_with_fallback, SUPPORTED_PROVIDERS

router = APIRouter()


class GenerateRequest(BaseModel):
    prompt: str
    provider: Optional[str] = "gemini"


class GenerateResponse(BaseModel):
    response: str
    used: Optional[str] = None


@router.post("/generate", response_model=GenerateResponse)
def generate(request: GenerateRequest):
    provider = (request.provider or "gemini").lower()
    if provider not in SUPPORTED_PROVIDERS:
        raise HTTPException(
            status_code=400,
            detail=f"provider must be one of: {', '.join(SUPPORTED_PROVIDERS)}",
        )
    try:
        text, used = generate_with_fallback(request.prompt, provider)
        return GenerateResponse(response=text, used=used)
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))