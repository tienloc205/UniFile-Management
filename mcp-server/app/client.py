import httpx
from typing import Any, Dict, Optional
from app.auth import resolve_effective_token
from app.config import settings
import logging

logger = logging.getLogger(__name__)


class CoreBackendClient:
    """HTTP client to communicate with Spring Boot Core Backend."""

    def __init__(
        self,
        base_url: str = settings.core_backend_url,
        timeout: float = settings.timeout_seconds,
        api_token: str = settings.api_token,
    ):
        self.base_url = base_url.rstrip("/")
        self.timeout = timeout
        self.api_token = api_token

    def _headers(self, token: Optional[str] = None) -> Dict[str, str]:
        effective = resolve_effective_token(token, fallback_token=self.api_token)
        if effective:
            return {"Authorization": f"Bearer {effective}"}
        if settings.require_client_token:
            raise PermissionError("Missing client Bearer token for multi-user MCP request")
        return {}

    async def list_files(self, connection_id: int, parent_id: Optional[str] = None) -> Any:
        url = f"{self.base_url}/api/v1/files"
        params = {"connectionId": connection_id}
        if parent_id:
            params["parentId"] = parent_id

        async with httpx.AsyncClient(timeout=self.timeout, headers=self._headers()) as client:
            resp = await client.get(url, params=params)
            resp.raise_for_status()
            return resp.json()

    async def get_file_metadata(self, file_id: int) -> Any:
        url = f"{self.base_url}/api/v1/files/{file_id}"
        async with httpx.AsyncClient(timeout=self.timeout, headers=self._headers()) as client:
            resp = await client.get(url)
            resp.raise_for_status()
            return resp.json()

    async def download_file(self, file_id: int) -> bytes:
        url = f"{self.base_url}/api/v1/files/{file_id}/content"
        async with httpx.AsyncClient(timeout=self.timeout, headers=self._headers()) as client:
            resp = await client.get(url)
            resp.raise_for_status()
            return resp.content

    async def get_file_text(self, file_id: int, max_chars: int = 10000) -> Dict[str, Any]:
        url = f"{self.base_url}/api/v1/files/{file_id}/text"
        async with httpx.AsyncClient(timeout=self.timeout, headers=self._headers()) as client:
            resp = await client.get(url, params={"maxChars": max_chars})
            resp.raise_for_status()
            return resp.json()

    async def delete_file(self, file_id: int, confirm: bool = True) -> Any:
        url = f"{self.base_url}/api/v1/files/{file_id}"
        async with httpx.AsyncClient(timeout=self.timeout, headers=self._headers()) as client:
            resp = await client.request("DELETE", url, json={"confirm": confirm})
            resp.raise_for_status()
            return {"status": "success", "file_id": file_id}

    async def search_files(self, query: str, mode: str = "keyword", limit: int = 10, mime_type: Optional[str] = None) -> Any:
        url = f"{self.base_url}/api/v1/search"
        params = {"q": query, "mode": mode, "limit": limit}
        if mime_type:
            params["types"] = mime_type

        async with httpx.AsyncClient(timeout=self.timeout, headers=self._headers()) as client:
            resp = await client.get(url, params=params)
            resp.raise_for_status()
            return resp.json()

    async def health_check(self) -> Dict[str, Any]:
        url = f"{self.base_url}/api/v1/health"
        async with httpx.AsyncClient(timeout=5.0) as client:
            resp = await client.get(url)
            resp.raise_for_status()
            return resp.json()


core_client = CoreBackendClient()
