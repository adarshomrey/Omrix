from fastapi import APIRouter, HTTPException
from pydantic import BaseModel
from app.services.normalize_service import normalize_query

router = APIRouter()


class NormalizeRequest(BaseModel):
    text: str


class NormalizeResponse(BaseModel):
    normalized: str


@router.post("/normalize", response_model=NormalizeResponse)
def normalize(request: NormalizeRequest):
    try:
        result = normalize_query(request.text)
        return NormalizeResponse(normalized=result)
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))