# Hướng dẫn khởi tạo Biến môi trường & Deploy UniFile-Management

Tài liệu này tổng hợp toàn bộ các biến môi trường cần thiết để khởi chạy `core-backend`, `ml-worker`, `postgres`, `mcp-server` và `frontend`.

Các biến này được đọc từ file `.env` / biến môi trường hệ thống / `docker-compose.yml`, sau đó map vào `core-backend/src/main/resources/application.yml`.

---

## 1. Danh sách biến môi trường

### A. Database (PostgreSQL + pgvector)

| Biến môi trường | Mặc định (Dev) | Bắt buộc khi Deploy | Mô tả |
| :--- | :--- | :---: | :--- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/unifiledb` | Có | JDBC URL kết nối PostgreSQL (Docker dùng `jdbc:postgresql://postgres:5432/unifiledb`) |
| `DB_USER` | `unifile` | Có | Username đăng nhập PostgreSQL |
| `DB_PASS` | `unifile_pass` | Có | Password đăng nhập PostgreSQL (cần đổi mạnh hơn trên Production) |

### B. Bảo mật & Lưu trữ Local

| Biến môi trường | Mặc định (Dev) | Bắt buộc khi Deploy | Mô tả |
| :--- | :--- | :---: | :--- |
| `CREDENTIALS_KEY` | *(rỗng — fallback key dev)* | **Bắt buộc** | Khóa bí mật dùng cho AES-256-GCM mã hóa OAuth token trong DB. **Tuyệt đối không dùng mặc định khi deploy thật.** |
| `LOCAL_STORAGE_ALLOWLIST` | `D:/,C:/Users,/data/local-storage` | Có | Danh sách thư mục gốc được phép mount cho `LocalStorageConnector`, ngăn cách bởi dấu `,` hoặc `;` (chống truy cập ngoài vùng cho phép) |

### C. Google Drive OAuth2

| Biến môi trường | Mặc định (Dev) | Bắt buộc khi Deploy | Mô tả |
| :--- | :--- | :---: | :--- |
| `GOOGLE_CLIENT_ID` | `placeholder` | Có (nếu dùng Drive thật) | Client ID lấy từ Google Cloud Console (nếu để `placeholder`, connector chạy chế độ Demo/Mock) |
| `GOOGLE_CLIENT_SECRET` | `placeholder` | Có (nếu dùng Drive thật) | Client Secret lấy từ Google Cloud Console |
| `GOOGLE_REDIRECT_URI` | `http://localhost:8080/api/v1/providers/google/oauth/callback` | Có (nếu đổi domain) | Callback URL đã đăng ký trên Google Cloud Console |

### D. ML Worker & Đồng bộ (Sync)

| Biến môi trường | Mặc định (Dev) | Bắt buộc khi Deploy | Mô tả |
| :--- | :--- | :---: | :--- |
| `ML_WORKER_URL` | `http://localhost:8000` | Có | URL của dịch vụ Python FastAPI ML Worker (Docker dùng `http://ml-worker:8000`) |
| `ML_TIMEOUT` | `30` | Không | Timeout (giây) khi `core-backend` gọi sang ML Worker |
| `ML_MODEL_NAME` | `clip-ViT-B-32` | Không | Tên model CLIP dùng trong `ml-worker` (lần đầu chạy sẽ tải ~350MB) |
| `SYNC_SCHEDULE_ENABLED` | `true` | Không | Bật/tắt lịch chạy đồng bộ tự động (`true` / `false`) |
| `SYNC_SCHEDULE_DELAY_MS` | `1800000` | Không | Chu kỳ đồng bộ định kỳ (mặc định 30 phút = `1800000` ms) |
| `SYNC_INITIAL_DELAY_MS` | `60000` | Không | Thời gian chờ trước lần đồng bộ đầu tiên sau khi khởi động (`60000` ms) |

### E. Server, Frontend & Dịch vụ phụ trợ

| Biến môi trường | Mặc định (Dev) | Bắt buộc khi Deploy | Mô tả |
| :--- | :--- | :---: | :--- |
| `SERVER_PORT` | `8080` | Không | Cổng chạy `core-backend` |
| `FRONTEND_URL` | `http://localhost:5173` | Có (nếu đổi domain) | URL của Frontend để backend redirect sau khi xác thực OAuth thành công |
| `CORE_BACKEND_URL` | `http://core-backend:8080` | Khi chạy MCP | URL của `core-backend` cho `mcp-server` gọi vào |
| `MCP_PORT` | `8090` | Không | Cổng chạy `mcp-server` |
| `PGADMIN_EMAIL` | `admin@unifile.local` | Không | Email đăng nhập pgAdmin (khi chạy `docker compose --profile tools up`) |
| `PGADMIN_PASSWORD` | `change_me_in_production` | Không | Mật khẩu đăng nhập pgAdmin |

---

## 2. Mẫu file `.env` để khởi chạy

Sao chép từ `.env.example` thành `.env` ở thư mục gốc dự án và điền giá trị thực tế:

```env
# ----- Database -----
DB_URL=jdbc:postgresql://localhost:5432/unifiledb
DB_USER=unifile
DB_PASS=your_strong_db_password

# ----- Security & Local Storage -----
CREDENTIALS_KEY=your_random_32_char_secret_key_here
LOCAL_STORAGE_ALLOWLIST=/data/local-storage

# ----- Google OAuth2 -----
GOOGLE_CLIENT_ID=your-google-client-id.apps.googleusercontent.com
GOOGLE_CLIENT_SECRET=your-google-client-secret
GOOGLE_REDIRECT_URI=http://localhost:8080/api/v1/providers/google/oauth/callback

# ----- Frontend & Backend -----
SERVER_PORT=8080
FRONTEND_URL=http://localhost:5173

# ----- ML Worker -----
ML_WORKER_URL=http://localhost:8000
ML_TIMEOUT=30
ML_MODEL_NAME=clip-ViT-B-32

# ----- Sync Scheduler -----
SYNC_SCHEDULE_ENABLED=true
SYNC_SCHEDULE_DELAY_MS=1800000
SYNC_INITIAL_DELAY_MS=60000

# ----- MCP Server -----
CORE_BACKEND_URL=http://localhost:8080
MCP_PORT=8090
```

---

## 3. Lưu ý quan trọng khi Deploy

1. **Tạo `CREDENTIALS_KEY` ngẫu nhiên:** Không dùng giá trị dev mặc định; có thể sinh chuỗi ngẫu nhiên dài (ví dụ bằng `openssl rand -base64 32`).
2. **Thu hẹp `LOCAL_STORAGE_ALLOWLIST`:** Trên Linux/Docker server, chỉ mở đúng thư mục dữ liệu (ví dụ `/data/local-storage`), không để `D:/` hay `C:/Users` như cấu hình dev Windows.
3. **Khớp domain OAuth & Frontend:** Khi lên domain thật (`https://...`), nhớ cập nhật đồng thời `FRONTEND_URL`, `GOOGLE_REDIRECT_URI` và cấu hình Authorized Redirect URI tương ứng trên Google Cloud Console.
4. **Xóa logic chặn thư mục `UniFile-Management` khi deploy:** Trong `LocalStorageConnector.java`, hiện đang có logic tạm thời (`EXCLUDED_PROJECT_DIR = "UniFile-Management"` / `isExcludedProjectPath()`) để tránh việc dev mount cả ổ đĩa `D:/` rồi sync luôn mã nguồn dự án vào DB. Khi deploy lên Production (đã có `LOCAL_STORAGE_ALLOWLIST` riêng), **xóa bỏ logic chặn này** (và test liên quan trong `LocalStorageConnectorTest.java`).
