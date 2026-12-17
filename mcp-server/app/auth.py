from contextvars import ContextVar
from typing import Iterable, Optional, Tuple
import json

from app.config import settings

# Lưu token của phiên/request MCP hiện tại (tách biệt theo từng asyncio task / SSE session)
request_api_token: ContextVar[Optional[str]] = ContextVar("request_api_token", default=None)


def extract_bearer_token(headers: Iterable[Tuple[bytes, bytes]]) -> Optional[str]:
    """Trích xuất Bearer token từ header Authorization hoặc X-Api-Token."""
    auth_value: Optional[str] = None
    x_api_token: Optional[str] = None

    for raw_name, raw_value in headers:
        name = raw_name.decode("latin-1").lower()
        if name == "authorization":
            auth_value = raw_value.decode("latin-1").strip()
        elif name == "x-api-token":
            x_api_token = raw_value.decode("latin-1").strip()

    if auth_value and auth_value.lower().startswith("bearer "):
        token = auth_value[7:].strip()
        return token or None
    if x_api_token:
        return x_api_token
    return None


def resolve_effective_token(
    explicit_token: Optional[str] = None,
    fallback_token: Optional[str] = None,
) -> Optional[str]:
    """
    Xác định token gửi sang Core Backend theo thứ tự ưu tiên:
    1. Token truyền tường minh cho lời gọi hiện tại
    2. Token của request/session MCP hiện tại (ContextVar)
    3. Fallback MCP_API_TOKEN (chỉ khi không bật require_client_token)
    """
    if explicit_token and explicit_token.strip():
        return explicit_token.strip()

    ctx_token = request_api_token.get()
    if ctx_token:
        return ctx_token

    if not settings.require_client_token:
        candidate = fallback_token if fallback_token is not None else settings.api_token
        if candidate and candidate.strip():
            return candidate.strip()

    return None


class TokenPassthroughMiddleware:
    """
    ASGI middleware trích xuất Authorization Bearer token từ mỗi kết nối/request MCP
    để cô lập dữ liệu theo từng user trên cùng 1 MCP Server.
    """

    def __init__(self, app):
        self.app = app

    async def __call__(self, scope, receive, send):
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return

        path = scope.get("path", "")
        token = extract_bearer_token(scope.get("headers", []))

        # Ở chế độ multi-user (require_client_token=True), từ chối request thiếu token
        if settings.require_client_token and path not in ("/health",) and not token:
            body = json.dumps({
                "error": "UNAUTHORIZED",
                "message": "Missing Authorization: Bearer <uf_pat_...> header",
            }).encode("utf-8")
            await send({
                "type": "http.response.start",
                "status": 401,
                "headers": [
                    (b"content-type", b"application/json"),
                    (b"content-length", str(len(body)).encode("ascii")),
                ],
            })
            await send({"type": "http.response.body", "body": body})
            return

        ctx_var_token = request_api_token.set(token)
        try:
            await self.app(scope, receive, send)
        finally:
            request_api_token.reset(ctx_var_token)
