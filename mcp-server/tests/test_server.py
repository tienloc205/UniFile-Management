import asyncio
from unittest.mock import AsyncMock, patch
from app import server


def test_search_files_calls_core_client():
    expected = {"query": "hop dong", "mode": "keyword", "total": 1, "results": [{"fileId": 1}]}
    with patch.object(server.core_client, "search_files", new=AsyncMock(return_value=expected)):
        res = asyncio.run(server.search_files(query="hop dong", mode="keyword", limit=5, mime_type="pdf"))
    assert res == expected


def test_read_file_uses_extracted_text_endpoint():
    expected = {"file_id": 10, "name": "doc.pdf", "source": "index", "content": "Hello PDF", "truncated": False}
    with patch.object(server.core_client, "get_file_text", new=AsyncMock(return_value=expected)):
        res = asyncio.run(server.read_file(file_id=10, max_chars=2000))
    assert res["content"] == "Hello PDF"


def test_delete_file_requires_confirm():
    res = asyncio.run(server.delete_file(file_id=10, confirm=False))
    assert res["error"] == "CONFIRMATION_REQUIRED"
