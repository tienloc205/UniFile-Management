"""
Embedding endpoints for text and image inputs.
Called only by core-backend (internal service).
"""
import logging

from fastapi import APIRouter, File, HTTPException, Request, UploadFile
from pydantic import BaseModel, Field

logger = logging.getLogger(__name__)
router = APIRouter()

MAX_IMAGE_BYTES = 10 * 1024 * 1024  # 10 MB


class TextEmbeddingRequest(BaseModel):
    text: str = Field(..., min_length=1, max_length=5000, description="Text to encode")


class EmbeddingResponse(BaseModel):
    embedding: list[float]
    model_version: str
    dimension: int


@router.post("/embeddings/text", response_model=EmbeddingResponse)
async def embed_text(request: Request, body: TextEmbeddingRequest):
    """
    Encode a text string to an embedding vector using CLIP.

    The resulting embedding is in the same space as image embeddings,
    enabling text-to-image cosine similarity search.
    """
    model = _get_model(request)
    try:
        embedding = model.encode_text(body.text)
        return EmbeddingResponse(
            embedding=embedding,
            model_version=model.model_name,
            dimension=len(embedding),
        )
    except Exception as e:
        logger.error(f"Text embedding error: {e}", exc_info=True)
        raise HTTPException(status_code=500, detail=f"Embedding failed: {str(e)}")


@router.post("/embeddings/image", response_model=EmbeddingResponse)
async def embed_image(request: Request, file: UploadFile = File(...)):
    """
    Encode an image file (JPG, PNG) to an embedding vector using CLIP.

    The resulting embedding is in the same space as text embeddings,
    enabling text-to-image cosine similarity search.
    """
    model = _get_model(request)
    image_bytes = await file.read()

    if len(image_bytes) > MAX_IMAGE_BYTES:
        raise HTTPException(
            status_code=413,
            detail=f"Image too large. Max size: {MAX_IMAGE_BYTES // (1024*1024)}MB"
        )

    if not file.content_type or not file.content_type.startswith("image/"):
        raise HTTPException(
            status_code=422,
            detail=f"Invalid content type: {file.content_type}. Expected image/jpeg or image/png."
        )

    try:
        embedding = model.encode_image_bytes(image_bytes)
        return EmbeddingResponse(
            embedding=embedding,
            model_version=model.model_name,
            dimension=len(embedding),
        )
    except Exception as e:
        logger.error(f"Image embedding error: {e}", exc_info=True)
        raise HTTPException(status_code=500, detail=f"Embedding failed: {str(e)}")


def _get_model(request: Request):
    """Get model from app state, raise 503 if not ready."""
    model = getattr(request.app.state, "clip_model", None)
    if not model or not model.is_loaded:
        raise HTTPException(status_code=503, detail="Model not ready. Please wait for startup.")
    return model
