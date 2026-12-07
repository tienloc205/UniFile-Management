"""
UniFile AI — Python MCP Server.

Triển khai MCP Tools cho AI Client / Agent (như Claude Desktop, Cursor, v.v.).
Tuân thủ chuẩn Model Context Protocol (MCP):
- search_files
- list_files
- get_file_metadata
- read_file
- download_file
- delete_file (yêu cầu xác nhận an toàn)

Toàn bộ thao tác nghiệp vụ được ủy quyền qua Core REST API (Spring Boot),
không truy cập database hoặc file storage trực tiếp.
"""
from typing import Any, Dict, Optional
from mcp.server.fastmcp import FastMCP
from app.auth import TokenPassthroughMiddleware
from app.client import core_client
from app.config import settings
import logging
import uvicorn

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger("unifile-mcp")

mcp = FastMCP(
    name=settings.server_name,
    instructions="""
    UniFile AI MCP Server provides tools to search, list, read, download,
    and manage files across connected storage providers (Local filesystem, Google Drive).
    All internal file IDs are 64-bit integers (Long).
    """,
    host=settings.mcp_host,
    port=settings.mcp_port,
)


@mcp.tool()
async def search_files(
    query: str,
    mode: str = "keyword",
    limit: int = 10,
    mime_type: Optional[str] = None
) -> Dict[str, Any]:
    """
    Tìm kiếm tệp trên tất cả các kho lưu trữ đã kết nối.
    - query: Từ khóa hoặc mô tả nội dung ảnh (ví dụ: 'món phở', 'báo cáo tài chính')
    - mode: 'keyword' (tìm văn bản/tên file) hoặc 'semantic' (tìm ảnh bằng mô tả ngôn ngữ tự nhiên)
    - limit: Số lượng kết quả trả về tối đa (mặc định 10)
    - mime_type: Lọc theo định dạng MIME (ví dụ: 'image/jpeg', 'application/pdf')
    """
    logger.info(f"MCP search_files: query='{query}', mode='{mode}', limit={limit}")
    try:
        return await core_client.search_files(query=query, mode=mode, limit=limit, mime_type=mime_type)
    except Exception as e:
        logger.warning(f"Core search endpoint chưa sẵn sàng hoặc lỗi: {e}")
        return {
            "status": "partial_or_stub",
            "message": f"Tìm kiếm tạm thời trả về stub (Search API sẽ hoàn thiện W3-W4): {str(e)}",
            "query": query,
            "mode": mode,
            "results": []
        }


@mcp.tool()
async def list_files(connection_id: int, folder_id: Optional[str] = None) -> Any:
    """
    Duyệt danh sách tệp và thư mục từ một nguồn lưu trữ cụ thể.
    - connection_id: ID nguồn lưu trữ (Long integer)
    - folder_id: ID thư mục cha do provider cấp (để trống nếu duyệt thư mục gốc)
    """
    logger.info(f"MCP list_files: connection_id={connection_id}, folder_id={folder_id}")
    try:
        return await core_client.list_files(connection_id=connection_id, parent_id=folder_id)
    except Exception as e:
        logger.error(f"Lỗi khi gọi list_files: {e}")
        return {"error": "FAILED_TO_LIST_FILES", "message": str(e)}


@mcp.tool()
async def get_file_metadata(file_id: int) -> Any:
    """
    Lấy thông tin chi tiết (metadata) của một tệp bằng ID nội bộ.
    - file_id: ID nội bộ của file (Long integer)
    """
    logger.info(f"MCP get_file_metadata: file_id={file_id}")
    try:
        return await core_client.get_file_metadata(file_id=file_id)
    except Exception as e:
        logger.error(f"Lỗi khi lấy metadata file_id={file_id}: {e}")
        return {"error": "FILE_NOT_FOUND", "message": str(e)}


@mcp.tool()
async def read_file(file_id: int, max_chars: int = 10000) -> Dict[str, Any]:
    """
    Đọc nội dung văn bản của file (TXT hoặc PDF có text) với giới hạn ký tự an toàn.
    - file_id: ID nội bộ của file (Long integer)
    - max_chars: Số ký tự tối đa trả về (mặc định 10.000, tối đa 50.000)
    """
    max_chars = min(max_chars, 50000)
    logger.info(f"MCP read_file: file_id={file_id}, max_chars={max_chars}")
    try:
        return await core_client.get_file_text(file_id=file_id, max_chars=max_chars)
    except Exception as e:
        logger.error(f"Lỗi khi đọc file_id={file_id}: {e}")
        return {"error": "CANNOT_READ_FILE", "message": str(e)}


@mcp.tool()
async def download_file(file_id: int) -> Dict[str, Any]:
    """
    Lấy thông tin và đường dẫn tải tệp xuống.
    - file_id: ID nội bộ của tệp (Long integer)
    """
    logger.info(f"MCP download_file: file_id={file_id}")
    try:
        metadata = await core_client.get_file_metadata(file_id=file_id)
        download_url = f"{core_client.base_url}/api/v1/files/{file_id}/content"
        return {
            "file_id": file_id,
            "name": metadata.get("name"),
            "size_bytes": metadata.get("sizeBytes"),
            "mime_type": metadata.get("mimeType"),
            "download_url": download_url
        }
    except Exception as e:
        logger.error(f"Lỗi download_file file_id={file_id}: {e}")
        return {"error": "DOWNLOAD_FAILED", "message": str(e)}


@mcp.tool()
async def delete_file(file_id: int, confirm: bool = False) -> Dict[str, Any]:
    """
    Xóa hoặc chuyển tệp vào thùng rác.
    - file_id: ID nội bộ của tệp (Long integer)
    - confirm: Bắt buộc truyền confirm=true để xác nhận xóa an toàn.
    """
    if not confirm:
        return {
            "error": "CONFIRMATION_REQUIRED",
            "message": "Thao tác xóa yêu cầu xác nhận rõ ràng từ người dùng (confirm=true). Hãy hỏi người dùng trước khi thực hiện."
        }
    logger.info(f"MCP delete_file confirmed: file_id={file_id}")
    try:
        return await core_client.delete_file(file_id=file_id, confirm=True)
    except Exception as e:
        logger.error(f"Lỗi xóa file file_id={file_id}: {e}")
        return {"error": "DELETE_FAILED", "message": str(e)}


def create_app():
    """Tạo ASGI app có gắn TokenPassthroughMiddleware cho chế độ multi-user."""
    return TokenPassthroughMiddleware(mcp.sse_app())


if __name__ == "__main__":
    # Khởi chạy FastMCP server qua SSE transport kèm middleware tách token theo từng user
    logger.info(
        "Starting UniFile Python MCP Server on %s:%s (SSE transport, require_client_token=%s)...",
        settings.mcp_host,
        settings.mcp_port,
        settings.require_client_token,
    )
    uvicorn.run(create_app(), host=settings.mcp_host, port=settings.mcp_port)
