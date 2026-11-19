"""Tests for embedding endpoints — using mocked model."""
import pytest
from unittest.mock import MagicMock, AsyncMock
from fastapi.testclient import TestClient
from app.main import app


@pytest.fixture
def mock_model():
    model = MagicMock()
    model.is_loaded = True
    model.model_name = "clip-ViT-B-32"
    model.dimension = 512
    model.encode_text.return_value = [0.1] * 512
    model.encode_image_bytes.return_value = [0.2] * 512
    return model


@pytest.fixture
def client(mock_model):
    app.state.clip_model = mock_model
    with TestClient(app) as c:
        yield c


def test_health_loaded(client, mock_model):
    response = client.get("/health")
    assert response.status_code == 200
    data = response.json()
    assert data["status"] == "healthy"
    assert data["model_loaded"] is True
    assert data["dimension"] == 512


def test_embed_text(client, mock_model):
    response = client.post("/internal/v1/embeddings/text", json={"text": "món phở"})
    assert response.status_code == 200
    data = response.json()
    assert len(data["embedding"]) == 512
    assert data["model_version"] == "clip-ViT-B-32"
    mock_model.encode_text.assert_called_once_with("món phở")


def test_embed_text_empty_fails(client):
    response = client.post("/internal/v1/embeddings/text", json={"text": ""})
    assert response.status_code == 422


def test_embed_image(client, mock_model, tmp_path):
    # Create a minimal PNG image (1x1 pixel)
    import struct, zlib
    def create_minimal_png():
        signature = b'\x89PNG\r\n\x1a\n'
        ihdr_data = struct.pack('>IIBBBBB', 1, 1, 8, 2, 0, 0, 0)
        ihdr_crc = zlib.crc32(b'IHDR' + ihdr_data)
        ihdr = struct.pack('>I', 13) + b'IHDR' + ihdr_data + struct.pack('>I', ihdr_crc)
        idat_data = zlib.compress(b'\x00\xff\xff\xff')
        idat_crc = zlib.crc32(b'IDAT' + idat_data)
        idat = struct.pack('>I', len(idat_data)) + b'IDAT' + idat_data + struct.pack('>I', idat_crc)
        iend_crc = zlib.crc32(b'IEND')
        iend = struct.pack('>I', 0) + b'IEND' + struct.pack('>I', iend_crc)
        return signature + ihdr + idat + iend

    response = client.post(
        "/internal/v1/embeddings/image",
        files={"file": ("test.png", create_minimal_png(), "image/png")}
    )
    assert response.status_code == 200
    data = response.json()
    assert len(data["embedding"]) == 512


def test_model_not_ready():
    """When model is not loaded, should return 503."""
    mock_unloaded = MagicMock()
    mock_unloaded.is_loaded = False
    app.state.clip_model = mock_unloaded
    with TestClient(app) as c:
        response = c.post("/internal/v1/embeddings/text", json={"text": "test"})
    assert response.status_code == 503
