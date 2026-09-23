from fastapi import APIRouter, HTTPException
from pydantic import BaseModel
from app.services.llm_service import generate_response

router = APIRouter()


class GenerateRequest(BaseModel):
    prompt: str


class GenerateResponse(BaseModel):
    response: str


@router.post("/generate", response_model=GenerateResponse)
def generate(request: GenerateRequest):
    try:
        result = generate_response(request.prompt)
        return GenerateResponse(response=result)
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))