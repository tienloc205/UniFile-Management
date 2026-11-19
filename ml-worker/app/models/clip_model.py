"""
CLIP Model wrapper using sentence-transformers.

Uses clip-ViT-B-32 which supports both image and text encoding
in the same vector space (512 dimensions), enabling cross-modal search
(text query → find similar images).
"""
import asyncio
import io
import logging
from typing import Optional

logger = logging.getLogger(__name__)


class CLIPModel:
    """
    Wrapper around sentence-transformers SentenceTransformer with CLIP.

    IMPORTANT: Image embeddings and text embeddings MUST use the same model
    instance to ensure they're in the same vector space for cosine similarity.
    """

    def __init__(self, model_name: str = "clip-ViT-B-32"):
        self.model_name = model_name
        self.model = None
        self.dimension: int = 512  # CLIP ViT-B/32 default

    async def load(self):
        """Load model in a thread pool to avoid blocking the event loop."""
        loop = asyncio.get_event_loop()
        await loop.run_in_executor(None, self._load_sync)

    def _load_sync(self):
        """Synchronous model loading (called from thread pool)."""
        from sentence_transformers import SentenceTransformer
        logger.info(f"Downloading/loading model: {self.model_name}")
        self.model = SentenceTransformer(self.model_name)
        # Determine actual embedding dimension
        test_embedding = self.model.encode("test", convert_to_tensor=False)
        self.dimension = len(test_embedding)
        logger.info(f"Model ready. Dimension: {self.dimension}")

    def encode_text(self, text: str) -> list[float]:
        """Encode text query to embedding vector."""
        if not self.model:
            raise RuntimeError("Model not loaded. Call load() first.")
        embedding = self.model.encode(text, convert_to_tensor=False, normalize_embeddings=True)
        return embedding.tolist()

    def encode_image_bytes(self, image_bytes: bytes) -> list[float]:
        """Encode image bytes to embedding vector."""
        if not self.model:
            raise RuntimeError("Model not loaded. Call load() first.")
        from PIL import Image
        image = Image.open(io.BytesIO(image_bytes)).convert("RGB")
        embedding = self.model.encode(image, convert_to_tensor=False, normalize_embeddings=True)
        return embedding.tolist()

    @property
    def is_loaded(self) -> bool:
        return self.model is not None
