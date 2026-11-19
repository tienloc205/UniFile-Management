from fastapi import APIRouter, Request
from pydantic import BaseModel

router = APIRouter()


class HealthResponse(BaseModel):
    status: str
    model_loaded: bool
    model_name: str
    dimension: int


@router.get("/health", response_model=HealthResponse)
async def health(request: Request):
    """Health check — reports model readiness."""
    model = getattr(request.app.state, "clip_model", None)
    loaded = model is not None and model.is_loaded
    return HealthResponse(
        status="healthy" if loaded else "loading",
        model_loaded=loaded,
        model_name=model.model_name if model else "unknown",
        dimension=model.dimension if loaded else 0,
    )
