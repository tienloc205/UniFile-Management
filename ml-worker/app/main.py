"""
UniFile ML Worker — FastAPI application entry point.

Provides image/text embedding endpoints using CLIP (clip-ViT-B-32).
This service is INTERNAL ONLY — not exposed to the internet.
Authorization is handled by core-backend; this service just does inference.
"""
from contextlib import asynccontextmanager
from fastapi import FastAPI
from app.models.clip_model import CLIPModel
from app.routers import health, embeddings
from app.config import settings
import logging

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(name)s - %(message)s"
)
logger = logging.getLogger(__name__)


@asynccontextmanager
async def lifespan(app: FastAPI):
    """Load model on startup, clean up on shutdown."""
    logger.info(f"Loading CLIP model: {settings.model_name}")
    clip_model = CLIPModel(settings.model_name)
    await clip_model.load()
    app.state.clip_model = clip_model
    logger.info(f"Model loaded. Dimension: {clip_model.dimension}")
    yield
    logger.info("Shutting down ML Worker")


app = FastAPI(
    title="UniFile ML Worker",
    description=(
        "Internal inference service for image/text embeddings using CLIP. "
        "Called only by core-backend. Not for public access."
    ),
    version="0.1.0",
    lifespan=lifespan,
    docs_url="/docs",   # Available for internal debugging
    redoc_url=None,
)

app.include_router(health.router, tags=["Health"])
app.include_router(embeddings.router, prefix="/internal/v1", tags=["Embeddings"])
