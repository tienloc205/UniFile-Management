# AGENTS.md — Hướng dẫn cho AI Agent làm việc trên UniFile-Management

Tài liệu này quy định kiến trúc, quy ước kỹ thuật, lệnh kiểm thử và quy trình làm việc bắt buộc khi đọc hoặc chỉnh sửa mã nguồn trong repository **UniFile-Management**.

---

## 1. Kiến trúc tổng thể & Ranh giới các Service

Dự án gồm 4 thành phần chính tách biệt trách nhiệm:

- **`core-backend/` (Java 21 + Spring Boot 3.3.5, port `8080`):**
  - Toàn bộ nghiệp vụ REST API (`/api/v1/*`), xác thực (HS256 JWT + Personal Access Token `uf_pat_...`), phân quyền RBAC (`OWNER`, `EDITOR`, `VIEWER`), Storage Connectors (`LOCAL`, `GOOGLE_DRIVE`), Sync/Indexing bất đồng bộ, Keyword/Semantic Search và PostgreSQL 16 + Flyway + pgvector.
- **`mcp-server/` (Python 3.12 + FastMCP, port `8090`):**
  - Chỉ đóng vai trò MCP tool gateway gọi REST API sang `core-backend` (gửi kèm `MCP_API_TOKEN`).
  - **Không** kết nối trực tiếp PostgreSQL và **không** đọc/ghi trực tiếp hệ thống tệp.
- **`ml-worker/` (Python 3.12 + FastAPI + CLIP, port `8000`):**
  - Chỉ thực hiện stateless inference (`/internal/v1/embeddings/text`, `/internal/v1/embeddings/image`, `/health`).
  - **Không** xử lý authorization hay metadata nghiệp vụ.
- **`frontend/` (React 19 + TypeScript + Vite + Tailwind CSS, port `5173`):**
  - Giao diện Web UI, proxy `/api` sang `core-backend` (`http://localhost:8080`).

---

## 2. Các quy tắc kỹ thuật bất biến (Do's & Don'ts)

1. **Kiểu định danh (ID Typing):**
   - Toàn bộ PK/FK nội bộ phải dùng PostgreSQL `BIGINT` / Java `Long`.
   - ID gốc từ provider bên ngoài (`source_file_id`) giữ nguyên kiểu `String` (`TEXT`).
2. **Database & Flyway Migrations:**
   - Mọi thay đổi schema phải tạo file migration mới theo thứ tự (`core-backend/src/main/resources/db/migration/V<N>__<mo_ta>.sql`).
   - **Không** chỉnh sửa các file migration `V1`–`V4` đã tồn tại.
3. **Xác thực & Phân quyền (AuthN / AuthZ):**
   - **Không** hardcode `userId = 1L`; mọi controller phải lấy `userService.getCurrentUserId()` từ `SecurityContextHolder`.
   - Mọi truy vấn `connectionId`, `fileId`, `jobId` ở tầng Service/Repository phải kiểm tra quyền sở hữu / thành viên qua `connection_member` (`OWNER` / `EDITOR` / `VIEWER`).
   - `VIEWER` chỉ được đọc/tải/tìm kiếm; `EDITOR` được upload/đổi tên/xóa/sync; chỉ `OWNER` mới được chia sẻ, quản lý thành viên và ngắt kết nối.
4. **Bảo mật & Bí mật:**
   - **Không** commit `.env`, API key, OAuth secret hay token thật lên Git.
   - Token OAuth lưu trong `provider_connection.credentials_ref` phải được mã hóa qua `CredentialCipher` (AES-256-GCM).
   - `LocalStorageConnector` phải giữ kiểm tra `LOCAL_STORAGE_ALLOWLIST`, chống path traversal (`..`) và symlink escape.

---

## 3. Quy ước tổ chức mã nguồn

- **Backend (`core-backend/src/main/java/com/unifile/core/`):**
  - Phân lớp rõ ràng: `controller/` → `service/` → `repository/` + `connector/`.
  - Lỗi nghiệp vụ ném qua `UnifileException` để `GlobalExceptionHandler` chuẩn hóa mã lỗi HTTP + `errorCode`.
  - Hằng số đặt trong `constant/` (`FileConstants`, `GoogleDriveConstants`, `MlConstants`, `SecurityConstants`).
- **Frontend (`frontend/src/`):**
  - Mọi lời gọi HTTP phải đi qua `authFetch` / `handleResponse` trong `services/httpClient.ts` và đặt đúng domain service:
    - `services/authService.ts` (đăng ký, đăng nhập, `/me`, PAT)
    - `services/providerService.ts` (kết nối nguồn lưu trữ, chia sẻ thành viên)
    - `services/fileService.ts` (duyệt, upload, download Blob, đổi tên, xóa)
  - **Không** gọi `fetch` trực tiếp trong component.

---

## 4. Lệnh Build & Kiểm thử chuẩn

Sau khi chỉnh sửa code, luôn chạy các lệnh kiểm tra tương ứng với module đã sửa:

- **Core Backend (unit tests, loại trừ test cần Docker Testcontainers):**
  ```powershell
  mvn -f core-backend/pom.xml test "-Dtest=!CoreBackendApplicationTests"
  ```
- **Frontend (TypeScript check + Vite production build):**
  ```powershell
  npm run build   # chạy trong thư mục frontend/
  ```
- **MCP Server (kiểm tra cú pháp / unit tests):**
  ```powershell
  python -m py_compile mcp-server/app/*.py
  pytest mcp-server/tests
  ```
- **ML Worker:**
  ```powershell
  pytest ml-worker/tests
  ```

---

## 5. Tài liệu & Quy trình Git

- Tham chiếu tài liệu đặc tả `docs/SRS_Unified_File_Management_AI_MCP_v1.1.md` trước khi thiết kế tính năng mới để khớp FR/NFR và API contract.
- **Ghi nhận Changelog bắt buộc sau mỗi công việc:** Mỗi khi hoàn thành xong một công việc hoặc thay đổi tính năng/sửa lỗi, luôn ghi chú lại đầy đủ nội dung các đầu công việc đã làm, danh sách file/module thay đổi và kết quả kiểm thử vào file `docs/changelog/YYYY-MM-DD.md` theo ngày hiện tại (tạo file mới nếu chưa có, hoặc cập nhật bổ sung nếu đã có file của ngày đó); các thiết kế/todo tồn đọng ghi vào `docs/task/YYYY-MM-DD.md`.
- Tạo nhánh `feat/<ten-tinh-nang>` từ `main`, đảm bảo test/build pass trước khi commit hoặc merge vào `main`.
