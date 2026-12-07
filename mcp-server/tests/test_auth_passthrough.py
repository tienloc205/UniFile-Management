import asyncio
import json
from unittest.mock import patch

import pytest

from app import auth
from app.auth import TokenPassthroughMiddleware, extract_bearer_token, resolve_effective_token
from app.client import CoreBackendClient


def test_extract_bearer_token_from_authorization_and_fallback_header():
    assert extract_bearer_token([(b"authorization", b"Bearer uf_pat_alice")]) == "uf_pat_alice"
    assert extract_bearer_token([(b"Authorization", b"bearer uf_pat_bob")]) == "uf_pat_bob"
    assert extract_bearer_token([(b"x-api-token", b"uf_pat_carol")]) == "uf_pat_carol"
    assert extract_bearer_token([(b"authorization", b"Basic abc")]) is None
    assert extract_bearer_token([]) is None


def test_client_headers_prefers_request_token_over_static_token():
    client = CoreBackendClient(base_url="http://localhost:8080", api_token="uf_pat_static")
    with patch.object(auth.settings, "require_client_token", False):
        # Không có request token -> fallback static token
        assert client._headers() == {"Authorization": "Bearer uf_pat_static"}

        # Có request token trong ContextVar -> ưu tiên request token
        ctx = auth.request_api_token.set("uf_pat_user_a")
        try:
            assert client._headers() == {"Authorization": "Bearer uf_pat_user_a"}
        finally:
            auth.request_api_token.reset(ctx)


def test_client_headers_blocks_missing_token_in_multiuser_mode():
    client = CoreBackendClient(base_url="http://localhost:8080", api_token="uf_pat_static")
    with patch.object(auth.settings, "require_client_token", True):
        assert resolve_effective_token(fallback_token="uf_pat_static") is None
        with pytest.raises(PermissionError):
            client._headers()

        ctx = auth.request_api_token.set("uf_pat_user_b")
        try:
            assert client._headers() == {"Authorization": "Bearer uf_pat_user_b"}
        finally:
            auth.request_api_token.reset(ctx)


def test_middleware_isolates_tokens_and_rejects_missing_when_required():
    observed_tokens = []

    async def dummy_app(scope, receive, send):
        observed_tokens.append(auth.request_api_token.get())
        await send({"type": "http.response.start", "status": 200, "headers": []})
        await send({"type": "http.response.body", "body": b"ok"})

    middleware = TokenPassthroughMiddleware(dummy_app)

    async def run_request(path: str, headers):
        messages = []

        async def receive():
            return {"type": "http.request", "body": b"", "more_body": False}

        async def send(msg):
            messages.append(msg)

        scope = {"type": "http", "path": path, "headers": headers}
        await middleware(scope, receive, send)
        return messages

    # 1. Hai user khác nhau gửi token riêng
    with patch.object(auth.settings, "require_client_token", True):
        res_a = asyncio.run(run_request("/sse", [(b"authorization", b"Bearer uf_pat_user_a")]))
        res_b = asyncio.run(run_request("/sse", [(b"authorization", b"Bearer uf_pat_user_b")]))
        assert res_a[0]["status"] == 200
        assert res_b[0]["status"] == 200
        assert observed_tokens == ["uf_pat_user_a", "uf_pat_user_b"]
        assert auth.request_api_token.get() is None

        # 2. Thiếu token ở chế độ multi-user -> trả 401
        res_unauth = asyncio.run(run_request("/sse", []))
        assert res_unauth[0]["status"] == 401
        payload = json.loads(res_unauth[1]["body"].decode("utf-8"))
        assert payload["error"] == "UNAUTHORIZED"

        # 3. /health vẫn cho qua
        res_health = asyncio.run(run_request("/health", []))
        assert res_health[0]["status"] == 200
