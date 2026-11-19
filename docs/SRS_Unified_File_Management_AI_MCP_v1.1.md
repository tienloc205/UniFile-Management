# SOFTWARE REQUIREMENTS SPECIFICATION (SRS)

## Nền tảng quản lý và tìm kiếm tệp đa nguồn tích hợp AI và MCP

**Tên tiếng Anh:** Unified File Management & Intelligent Search Platform with MCP  
**Tên viết tắt (đề xuất):** UniFile AI  
**Phiên bản tài liệu:** 1.1 — Draft for review (Java Spring Boot + Long IDs)  
**Ngày:** 19/11/2026  
**Môn học:** Dự án công nghệ  
**Thời lượng thực hiện:** 6 tuần  
**Trạng thái:** Đặc tả đề xuất, cần nhóm và giảng viên phê duyệt phạm vi

> **Thay đổi phiên bản 1.1:** Backend lõi chuyển sang **Java 21 + Spring Boot**, MCP Server sử dụng **Python + FastMCP (hoặc MCP Python SDK)** và triển khai độc lập, còn mô hình ML chạy qua **Python + FastAPI ML Worker**. Toàn bộ khóa chính/khóa ngoại nội bộ sử dụng **PostgreSQL `BIGINT` / Java `Long`**, không dùng UUID. Định danh gốc từ các provider vẫn giữ kiểu `String` vì không kiểm soát được định dạng do provider trả về.

> **Quy ước phân biệt:** Các mục có nhãn **[MVP]** là phạm vi cam kết đề xuất trong 6 tuần; **[Stretch]** thực hiện khi còn thời gian; **[Future]** là định hướng sau môn học. Các giới hạn, chỉ tiêu hiệu năng và phân công trong tài liệu là **giả định/đề xuất ban đầu**, không phải yêu cầu đã được giảng viên xác nhận.

---

## 1. Giới thiệu

### 1.1. Mục đích

Tài liệu xác định bài toán, phạm vi, yêu cầu chức năng và phi chức năng, giao diện, dữ liệu, kiến trúc, quy trình vận hành, tiêu chí nghiệm thu và kế hoạch phát triển cho **UniFile AI**. Đối tượng đọc: giảng viên, nhóm phát triển, kiểm thử viên và người đánh giá sản phẩm.

### 1.2. Bối cảnh và vấn đề

File cá nhân/doanh nghiệp nằm phân tán ở nhiều nơi: thư mục trên máy tính, Google Drive, OneDrive và các kho lưu trữ khác. Mỗi nguồn có giao diện, API và cơ chế tìm kiếm riêng. Tên file thường không phản ánh nội dung, đặc biệt là ảnh, video và tài liệu scan. Người dùng phải tìm lần lượt ở nhiều nơi, còn ứng dụng AI phải tích hợp riêng với từng dịch vụ.

### 1.3. Mục tiêu sản phẩm

- Cung cấp giao diện và API thống nhất để **liệt kê, xem, tải lên/xuống và thao tác file** trên các nguồn được hỗ trợ.
- Xây dựng **chỉ mục hợp nhất** từ metadata và nội dung có thể trích xuất, **không bắt buộc sao chép toàn bộ file gốc** về server.
- Tìm kiếm bằng **tên/từ khóa** và **ngữ nghĩa**, bao gồm truy vấn văn bản tìm hình ảnh liên quan.
- Cung cấp **REST API** cho web client và **MCP Server** cho AI client/agent sử dụng cùng một hệ thống nghiệp vụ.
- Chứng minh hiệu quả bằng các bài kiểm thử chức năng, tích hợp, bảo mật và thực nghiệm tìm kiếm.

### 1.4. Định nghĩa thuật ngữ

| Thuật ngữ | Định nghĩa |
|---|---|
| Provider | Nguồn lưu trữ, ví dụ thư mục local hoặc Google Drive |
| Connector | Adapter kết nối provider và chuyển đổi thao tác sang giao diện chung |
| Metadata | Thuộc tính file như tên, loại, kích thước, nguồn, thời gian sửa |
| Indexing | Quá trình trích xuất và lưu dữ liệu phục vụ tìm kiếm |
| Embedding | Vector số biểu diễn ý nghĩa nội dung/văn bản/ảnh |
| Semantic Search | Truy hồi dựa trên độ tương đồng ngữ nghĩa |
| Hybrid Search | Kết hợp truy hồi từ khóa và vector |
| MCP | Model Context Protocol, chuẩn kết nối AI client với tools/resources |
| Local Agent | Tiến trình chạy trên máy người dùng để truy cập các thư mục được cấp phép |
| MVP | Sản phẩm khả dụng tối thiểu để chứng minh bài toán |

### 1.5. Các bên liên quan

| Bên liên quan | Vai trò / mối quan tâm |
|---|---|
| Giảng viên | Đề xuất đề tài, duyệt phạm vi, đánh giá kết quả |
| Người dùng cuối | Kết nối nguồn, duyệt và tìm file |
| Nhóm phát triển | Thiết kế, lập trình, triển khai, kiểm thử |
| Người tích hợp API | Sử dụng REST API để khai thác file/search |
| Người dùng AI Agent | Truy vấn và thao tác thông qua MCP |
| Nhà cung cấp dịch vụ | Áp đặt giới hạn API, OAuth, quyền truy cập |

---

## 2. Phạm vi và giả định

### 2.1. Phạm vi chức năng theo mức độ ưu tiên

| Nhóm | [MVP] — Bắt buộc đề xuất | [Stretch] — Nếu còn thời gian | [Future] |
|---|---|---|---|
| Provider | Local folder (thư mục được cấp phép), Google Drive | OneDrive | Dropbox, NAS, SharePoint |
| Quản lý file | Danh sách, xem metadata, xem trước file phù hợp, upload, download, đổi tên, xóa theo khả năng connector | Di chuyển/copy giữa nguồn | Chia sẻ, phiên bản file, recycle bin thống nhất |
| Đồng bộ | Quét lần đầu + nút đồng bộ thủ công, cập nhật index theo delta logic đơn giản | Quét định kỳ/change notification | Đồng bộ sự kiện thời gian gần thực |
| Indexing | Metadata; text cho TXT/PDF có text; vector ảnh | DOCX, OCR PDF scan, video keyframes | Audio/video indexing đầy đủ |
| Search | Keyword + text-to-image semantic search | Hybrid ranking, lọc nâng cao | Multimodal cross-modal search quy mô lớn |
| API | REST API file/search/provider | Webhook, job APIs mở rộng | API cho enterprise |
| MCP | `search_files`, `list_files`, `get_file_metadata`, `read_file`, `download_file` và `delete_file` có xác nhận/quyền | `upload_file`, `move_file` | Agent workflow đa bước |
| Frontend | Web Explorer, kết nối nguồn, tìm kiếm, hiển thị kết quả | Preview đa dạng, quản lý jobs | Desktop/mobile app |
| Security | OAuth/credential an toàn, phân quyền theo tài khoản, kiểm tra đường dẫn local, log thao tác | Audit dashboard | RBAC doanh nghiệp, DLP |

**Quyết định phạm vi quan trọng:** Google Photos **không nằm trong MVP** vì khả năng truy cập thư viện của API có thể bị hạn chế theo chính sách hiện hành. Nếu làm thử, phải xác minh API/quyền sử dụng thực tế. Video, OCR và RAG không được coi là tiêu chí qua môn cho MVP.

### 2.2. Ngoài phạm vi MVP

- Tự huấn luyện mô hình thị giác/ngôn ngữ từ đầu.
- Lưu trữ và đồng bộ vật lý toàn bộ dữ liệu từ các provider về một kho trung tâm.
- Quản lý đa tổ chức/multi-tenant, phân quyền doanh nghiệp phức tạp.
- Hệ thống đồng bộ hai chiều tự động như Dropbox/OneDrive client.
- Tìm kiếm video theo từng đoạn thời gian hoặc nội dung âm thanh.
- AI tự ý xóa hoặc di chuyển file mà không có xác nhận hợp lệ.

### 2.3. Giả định và ràng buộc

1. **Quy mô môn học:** Demo trên 1 môi trường, số lượng dữ liệu thử nghiệm giới hạn; nhóm tự xây bộ test và có quyền sử dụng dữ liệu.
2. **Xác thực:** MVP có thể dùng một người dùng demo được xác thực, nhưng **mọi kết nối và file đều ràng buộc với chủ sở hữu**; không bỏ kiểm tra quyền ở backend.
3. **Local:** MVP triển khai local connector trên **cùng máy chạy backend** và chỉ cho phép một/một số thư mục được cấu hình (allowlist). Truy cập máy người dùng từ xa cần local agent — **[Future/Stretch]**.
4. **Cloud:** Google Drive sử dụng OAuth với scope tối thiểu phù hợp; mức thao tác phụ thuộc quyền tài khoản và scope được cấp. Nếu quyền hoặc quy trình xét duyệt ứng dụng không cho phép, phải thu hẹp thao tác cloud và ghi nhận rõ ở demo.
5. **Mô hình ML:** Tận dụng mô hình image-text embedding có sẵn để đưa truy vấn văn bản và ảnh về cùng không gian biểu diễn.
6. **Kiểu file trong MVP:** PDF có text, TXT và hình ảnh JPG/PNG; các định dạng khác có thể chỉ hỗ trợ metadata.
7. **Xóa file:** Chỉ cho phép khi nguồn hỗ trợ và có quyền; UI/MCP yêu cầu xác nhận rõ; thao tác có thể là chuyển vào thùng rác thay vì xóa vĩnh viễn, tùy provider.

---

## 3. Mô tả tổng quan hệ thống

### 3.1. Kiến trúc logic (2 service nghiệp vụ chính + 1 ML Worker hỗ trợ)

```mermaid
flowchart TB
  subgraph Clients[Clients]
    WEB[React Web File Explorer]
    EXT[Ứng dụng REST bên ngoài]
    AI[AI Client / Agent]
  end

  subgraph Core[UniFile AI - Java]
    API[Spring Boot Core
REST API / Spring Security]
    FM[File Manager]
    CON[Storage Connector Interface]
    SYNC[Sync / Indexing Jobs]
    SEARCH[Keyword / Semantic Search]
  end

  subgraph MCPLayer[MCP Server - Python]
    MCP[Python MCP Server
FastMCP / MCP SDK]
  end

  subgraph Inference[AI/ML hỗ trợ - Python]
    ML[FastAPI ML Worker
Image/Text Encoder]
  end

  subgraph Persistence[Persistence]
    DB[(PostgreSQL + pgvector
BIGINT/Long IDs)]
  end

  subgraph Storage[Data Sources]
    LOCAL[(Allowlisted Local Folders)]
    DRIVE[(Google Drive)]
    OD[(OneDrive - Stretch)]
  end

  WEB -->|HTTPS / JSON| API
  EXT -->|HTTPS / JSON| API
  AI -->|MCP| MCP
  MCP -->|REST API / user context| API
  API --> FM
  API --> SEARCH
  API --> SYNC
  FM --> CON
  SYNC --> CON
  SYNC -->|HTTP internal / image bytes| ML
  SEARCH -->|HTTP internal / text query| ML
  SYNC --> DB
  SEARCH --> DB
  CON --> LOCAL
  CON --> DRIVE
  CON -.-> OD
```

**Nguyên tắc kiến trúc:** **Hai service nghiệp vụ** là (1) **Spring Boot Unified File Management Service** (modular monolith) và (2) **Python MCP Server** độc lập. **Python ML Worker** là **thành phần inference kỹ thuật** được backend gọi qua HTTP, không phải nơi chứa nghiệp vụ hoặc authz. MCP Server dùng REST API chung, **không** truy cập DB/provider hay gọi trực tiếp ML Worker. Đồng bộ/indexing điều phối tại Spring Boot; có thể dùng `@Async`/`@Scheduled` với executor giới hạn cho MVP. Không cần tách microservices hay bổ sung broker nếu tải demo chưa đòi hỏi.

**Luồng phụ thuộc:** Spring Boot → ML Worker (image/text embeddings); Spring Boot → PostgreSQL/pgvector; Spring Boot → storage providers; MCP Server → Spring Boot. ML Worker phải dùng **cùng image-text model/version** cho embedding ảnh và truy vấn text. Mỗi lời gọi inference cần timeout, giới hạn kích thước payload, retry có kiểm soát và xử lý trạng thái worker không sẵn sàng.

### 3.2. Các module và trách nhiệm

| Module | Trách nhiệm | Không chịu trách nhiệm |
|---|---|---|
| Spring Boot API/Auth | Spring Web MVC, Spring Security/OAuth2, Bean Validation, OpenAPI, rate-limit cơ bản | Truy cập provider trực tiếp |
| Provider Manager | Kết nối/ngắt nguồn, quản lý scope, tình trạng kết nối | Thu thập nội dung AI |
| Connector Layer | Chuẩn hóa list/read/write/delete capabilities | Xếp hạng search |
| File Manager | Nghiệp vụ file, kiểm quyền, stream upload/download | Lưu bản sao tất cả file |
| Spring Boot Sync/Indexer | Quét file, phát hiện thay đổi, quản lý trạng thái job; gọi ML Worker | Giao tiếp trực tiếp AI client |
| Python ML Worker | Encode ảnh và văn bản vào cùng vector space qua FastAPI; trả model version/dimension | Quyết định quyền truy cập hoặc lưu token cloud |
| Search Service | Keyword/vector search, filter, ranking | Thao tác phá hủy file |
| Python MCP Server | Khai báo tools bằng Python FastMCP / MCP SDK, kiểm tra đầu vào, chuyển lời gọi sang REST API | Bỏ qua nghiệp vụ/quyền ở service lõi |
| Web UI | Explorer và trạng thái đồng bộ/tìm kiếm | Xác thực dữ liệu thay backend |

### 3.3. Bối cảnh tương tác

```mermaid
flowchart LR
  U[Người dùng] --> UI[Web UI]
  U --> A[AI Client]
  UI --> CORE[Unified File Service]
  A --> MCP[MCP Server]
  MCP --> CORE
  CORE <--> L[Local]
  CORE <--> G[Google Drive]
  CORE --> IDX[(Search Index)]
```

---

## 4. Vai trò người dùng và use cases

### 4.1. Tác nhân

- **End User:** kết nối, duyệt, tìm kiếm và thao tác file của chính mình.
- **AI Client/Agent:** sử dụng tool thông qua MCP theo danh tính/phạm vi truy cập được cấp.
- **Cloud Storage Provider:** hệ thống bên ngoài cung cấp OAuth/API.
- **Indexer Job:** tiến trình nền định kỳ/theo yêu cầu, cập nhật metadata và embeddings.

### 4.2. Danh sách use case

| ID | Use case | Actor | Ưu tiên |
|---|---|---|---|
| UC-01 | Kết nối nguồn Local/Google Drive | End User | Must |
| UC-02 | Duyệt file/thư mục hợp nhất hoặc theo nguồn | End User | Must |
| UC-03 | Xem metadata, xem trước/tải file | End User | Must |
| UC-04 | Upload, đổi tên, xóa file khi được phép | End User | Must |
| UC-05 | Khởi tạo và xem trạng thái indexing/sync | End User | Must |
| UC-06 | Tìm kiếm tên/từ khóa trên các nguồn | End User | Must |
| UC-07 | Tìm ảnh bằng mô tả văn bản | End User | Must |
| UC-08 | Truy vấn file qua MCP Server | AI Client | Must |
| UC-09 | Thao tác an toàn qua MCP theo quyền và xác nhận | AI Client | Must |
| UC-10 | Thêm OneDrive và tìm kiếm đa nguồn 3 provider | End User | Could |

---

## 5. Yêu cầu chức năng chi tiết (Functional Requirements)

**Mẫu:** ID, mức ưu tiên, yêu cầu, kiểm chứng chấp nhận. Tất cả yêu cầu **MUST** của MVP cần có test tương ứng.

### 5.1. Quản lý nguồn kết nối

| ID | Mức | Yêu cầu | Điều kiện nghiệm thu |
|---|---|---|---|
| FR-01 | Must | Hệ thống cho phép thêm local root trong allowlist | Truy cập được thư mục hợp lệ, từ chối đường dẫn ngoài allowlist |
| FR-02 | Must | Hệ thống cho phép OAuth kết nối Google Drive | Kết nối thành công, token được lưu bảo mật, UI hiển thị trạng thái |
| FR-03 | Must | Liệt kê các provider đã kết nối, trạng thái và capabilities | API trả đúng trạng thái, tính năng theo provider |
| FR-04 | Must | Cho phép ngắt kết nối và thu hồi credential nội bộ | Ngắt xong không thể truy cập qua token cũ trong hệ thống |
| FR-05 | Could | Kết nối OneDrive qua Microsoft Graph | Liệt kê/tìm được file trên OneDrive |

### 5.2. Quản lý file

| ID | Mức | Yêu cầu | Điều kiện nghiệm thu |
|---|---|---|---|
| FR-06 | Must | Duyệt danh sách file/thư mục, phân trang | Trả đúng provider/folder, có pagination |
| FR-07 | Must | Xem metadata file (tên, loại, size, modified, source, path/link) | Metadata chuẩn hóa và gắn nguồn gốc |
| FR-08 | Must | Download hoặc stream nội dung file có quyền | File nhận được đúng nội dung, không lộ credential |
| FR-09 | Must | Upload file vào thư mục được phép | File xuất hiện ở provider và được index sau đồng bộ |
| FR-10 | Must | Đổi tên file khi provider hỗ trợ | Provider được cập nhật; index phản ánh tên mới |
| FR-11 | Must | Xóa/chuyển thùng rác có kiểm tra quyền và xác nhận | Không thao tác khi thiếu quyền/xác nhận; index cập nhật sau thành công |
| FR-12 | Must | Trả lỗi rõ khi provider không hỗ trợ thao tác | API trả mã `UNSUPPORTED_OPERATION`, UI giải thích được |

### 5.3. Indexing và đồng bộ

| ID | Mức | Yêu cầu | Điều kiện nghiệm thu |
|---|---|---|---|
| FR-13 | Must | Bắt đầu scan/index theo provider đã kết nối | Tạo job và trả job_id |
| FR-14 | Must | Thu thập metadata, định danh thống nhất `provider + source_file_id` | Không nhân bản bản ghi khi scan lặp lại |
| FR-15 | Must | Trích text từ TXT/PDF dạng text | Truy vấn từ khóa trong nội dung tìm thấy file |
| FR-16 | Must | Tạo image embeddings cho JPG/PNG | Text-to-image search trả ảnh liên quan trong bộ test |
| FR-17 | Must | Ghi nhận trạng thái job: queued/running/completed/failed | Web/API theo dõi được số lượng thành công/lỗi |
| FR-18 | Must | Đồng bộ lại và phát hiện file mới/sửa/xóa với nguồn khả dụng | Index cập nhật, không giữ kết quả của file đã xóa sau sync |
| FR-19 | Must | Không ngừng cả job khi một file bị lỗi | Có per-file error/retry hoặc skip và log |
| FR-20 | Could | Index tự động theo lịch | File mới xuất hiện trong index sau đợt scan định kỳ |

### 5.4. Tìm kiếm

| ID | Mức | Yêu cầu | Điều kiện nghiệm thu |
|---|---|---|---|
| FR-21 | Must | Tìm theo tên, metadata và văn bản trích xuất | Trả kết quả đúng với từ khóa có trong test corpus |
| FR-22 | Must | Tìm ảnh bằng câu truy vấn văn bản tiếng Việt hoặc tiếng Anh theo khả năng model | Trả danh sách ảnh xếp hạng theo similarity |
| FR-23 | Must | Lọc theo provider và file type | Kết quả chỉ thuộc các bộ lọc được chọn |
| FR-24 | Must | Mỗi kết quả có nguồn, tên, vị trí, loại file, score nếu phù hợp | Người dùng phân biệt được file thuộc nguồn nào |
| FR-25 | Must | Chỉ tìm và trả file người gọi được quyền truy cập | Test truy cập trái phép không lộ metadata/nội dung |
| FR-26 | Could | Hybrid ranking keyword + vector | Có phương án kết hợp và test so sánh chất lượng |

### 5.5. REST API và MCP

| ID | Mức | Yêu cầu | Điều kiện nghiệm thu |
|---|---|---|---|
| FR-27 | Must | REST API thống nhất cho providers/files/search/jobs | OpenAPI mô tả, test tích hợp pass |
| FR-28 | Must | MCP Server cung cấp tools `search_files`, `list_files`, `get_file_metadata`, `read_file`, `download_file` | AI client hoặc MCP Inspector gọi được, đúng schema |
| FR-29 | Must | MCP tool `delete_file` chỉ thực hiện khi có quyền và xác nhận hợp lệ | Không xóa khi chưa có xác nhận; tool trả lỗi an toàn |
| FR-30 | Must | MCP chuyển lỗi nghiệp vụ rõ ràng, không lộ token/secret | Tool phản hồi có cấu trúc, test lỗi pass |
| FR-31 | Must | MCP thực thi theo ngữ cảnh danh tính và quyền của người gọi | Không thể dùng MCP để vượt qua quyền REST |

### 5.5.1. Ràng buộc triển khai và tích hợp (phi chức năng kỹ thuật)

- **IMPL-01:** Core REST API, nghiệp vụ file, auth, indexing orchestration và search được lập trình bằng **Java 21 + Spring Boot**.
- **IMPL-02:** MCP Server độc lập sử dụng **Python + FastMCP (hoặc MCP SDK)**, chỉ gọi Core REST API, không truy cập DB hoặc nguồn lưu trữ trực tiếp.
- **IMPL-03:** Thành phần ML sử dụng **Python + FastAPI** để cung cấp inference ảnh/text; không là nguồn chân lý cho quyền truy cập hoặc file metadata.
- **IMPL-04:** Mọi PK/FK nội bộ phải là **PostgreSQL BIGINT / Java Long**; ID do provider bên ngoài cấp giữ nguyên `String`.
- **IMPL-05:** API contract và integration tests bao phủ lỗi timeout/network/model worker và sai phiên bản embedding.

### 5.6. Frontend

| ID | Mức | Yêu cầu | Điều kiện nghiệm thu |
|---|---|---|---|
| FR-32 | Must | Web UI liệt kê nguồn, điều hướng thư mục | Duyệt được ít nhất local + Google Drive |
| FR-33 | Must | Tìm kiếm toàn cục, hiển thị kết quả theo nguồn | Kết quả có name/type/provider và mở được chi tiết |
| FR-34 | Must | Hiển thị tiến độ/trạng thái indexing và lỗi kết nối | Thông tin khớp API |
| FR-35 | Must | Xác nhận thao tác xóa/ghi thay đổi nguy hiểm | Không gửi lệnh xóa khi người dùng hủy |

---

## 6. Yêu cầu phi chức năng (Non-functional Requirements)

> **Chỉ tiêu dưới đây là mục tiêu thử nghiệm ban đầu trên môi trường demo**, cần điều chỉnh theo cấu hình máy, quy mô dữ liệu và đặc điểm model.

| ID | Nhóm | Yêu cầu/Chỉ tiêu nghiệm thu đề xuất |
|---|---|---|
| NFR-01 | Performance | Với bộ dữ liệu 1.000 file đã index và một người dùng thử, keyword search p95 ≤ 2 giây (loại trừ thời gian mở file nguồn) |
| NFR-02 | Performance | Semantic text-to-image search p95 ≤ 3 giây trên cùng bộ dữ liệu, khi model đã load |
| NFR-03 | Reliability | Lỗi xử lý 1 file không làm hỏng cả job; job báo tổng thành công/thất bại |
| NFR-04 | Consistency | Sau thao tác file qua hệ thống, metadata/index cập nhật hoặc được đánh dấu chờ sync; sau resync thủ công phải hội tụ |
| NFR-05 | Security | Không lưu OAuth token ở plaintext trong log/frontend; secret qua biến môi trường hoặc secret store, mã hóa token lưu trữ khi khả thi |
| NFR-06 | Security | AuthZ trên mọi file/API/MCP tool; kiểm tra ownership/permission trước khi đọc/ghi/xóa |
| NFR-07 | Security | Local file access giới hạn root allowlist; chống `../` path traversal và symlink escape |
| NFR-08 | Security | Tài khoản cloud chỉ cấp scope tối thiểu; token hết hạn được xử lý an toàn; không expose provider access tokens |
| NFR-09 | Usability | Người mới sử dụng có thể kết nối nguồn, index và tìm được file theo hướng dẫn demo |
| NFR-10 | Maintainability | Connector tuân theo interface chung; thêm provider không sửa core search/API ở mức đáng kể |
| NFR-11 | Observability | Có structured log kèm request_id/job_id, log lỗi connector và thời gian search/index |
| NFR-12 | Compatibility | REST API dùng JSON/OpenAPI; Python MCP Server (FastMCP / MCP SDK) tuân thủ phiên bản chuẩn MCP và kiểm thử với ít nhất một MCP client (như Claude Desktop / MCP Inspector) |
| NFR-13 | Data Privacy | Không đưa nội dung file tới API AI bên ngoài khi chưa được cho phép; dữ liệu demo có quyền sử dụng và không chứa bí mật thực |
| NFR-14 | Recoverability | Sau restart backend, file metadata/index đã hoàn tất vẫn truy vấn được; job lỗi có thể chạy lại |

---

## 7. Dữ liệu và thiết kế lưu trữ

### 7.1. Mô hình dữ liệu logic (BIGINT/Long)

```mermaid
erDiagram
  USER ||--o{ PROVIDER_CONNECTION : owns
  PROVIDER_CONNECTION ||--o{ FILE_RECORD : contains
  FILE_RECORD ||--o{ CONTENT_INDEX : has
  PROVIDER_CONNECTION ||--o{ SYNC_JOB : runs
  SYNC_JOB ||--o{ INDEX_ERROR : reports
  USER ||--o{ AUDIT_LOG : generates

  USER {
    bigint id PK
    string email
  }
  PROVIDER_CONNECTION {
    bigint id PK
    bigint user_id FK
    string provider_type
    string status
    string credentials_ref
    json capabilities
  }
  FILE_RECORD {
    bigint id PK
    bigint connection_id FK
    string source_file_id
    string name
    string mime_type
    bigint size_bytes
    string source_parent_id
    string path_or_url
    datetime modified_at
    string content_fingerprint
    boolean deleted
  }
  CONTENT_INDEX {
    bigint id PK
    bigint file_id FK
    string index_kind
    text extracted_text
    vector embedding
    string model_version
    datetime indexed_at
  }
  SYNC_JOB {
    bigint id PK
    bigint connection_id FK
    string status
    int scanned_count
    int failed_count
    datetime started_at
  }
  INDEX_ERROR {
    bigint id PK
    bigint sync_job_id FK
    string source_file_id
    string error_code
  }
  AUDIT_LOG {
    bigint id PK
    bigint user_id FK
    string action
    bigint file_id FK
    datetime created_at
  }
```

### 7.2. Quy tắc dữ liệu

- **ID nội bộ:** `USER.id`, `PROVIDER_CONNECTION.id`, `FILE_RECORD.id`, `CONTENT_INDEX.id`, `SYNC_JOB.id`, `INDEX_ERROR.id`, `AUDIT_LOG.id` và mọi khóa ngoại tương ứng sử dụng PostgreSQL `BIGINT`, ánh xạ Java `Long`. Khóa chính tự sinh bằng `GENERATED BY DEFAULT AS IDENTITY` (hoặc `@GeneratedValue(strategy = GenerationType.IDENTITY)`). **Không sử dụng UUID** trong thiết kế MVP.
- **ID bên ngoài:** `source_file_id` và `source_parent_id` là `VARCHAR/TEXT` vì Google Drive/OneDrive có định danh dạng chuỗi; không ép chúng về `Long`. Phân biệt rõ `file.id` (nội bộ, Long) với `source_file_id` (ngoài, String).
- Unique key cho file theo **`(connection_id, source_file_id)`**; đường dẫn/tên không phải định danh bất biến.
- Giữ metadata và embedding ở trung tâm; file gốc vẫn ở provider trừ khi cần đọc tạm để xử lý.
- Khi file đổi nội dung, hash/version/modified time (tùy provider) giúp quyết định re-index.
- Khi file bị xóa hoặc mất quyền, kết quả phải bị loại khỏi tìm kiếm và tránh phục vụ từ cache.
- Chỉ lưu trường tối thiểu cần thiết để phục vụ chức năng; tách dữ liệu kết nối/token khỏi dữ liệu công khai.
- Embeddings hình ảnh và embedding truy vấn text **phải cùng mô hình/không gian vector**. Không so cosine trực tiếp giữa vector của hai mô hình không tương thích.

### 7.3. Công nghệ chốt đề xuất cho MVP

| Tầng | Công nghệ | Vai trò / lý do |
|---|---|---|
| Core Backend | **Java 21 + Spring Boot (Spring Web, Validation)** | Quản lý file, providers, search orchestration, REST API |
| Security | **Spring Security + OAuth2 Client** | Xác thực ứng dụng, kết nối Google OAuth, phân quyền |
| Database Access | **Spring Data JPA + JDBC/native SQL** | CRUD metadata bằng JPA; truy vấn pgvector/full-text bằng SQL nếu cần |
| Frontend | **React + TypeScript** | File Explorer và trạng thái jobs |
| DB & Vector | **PostgreSQL + pgvector** | `BIGINT` PK, metadata và vector index |
| Text Search | PostgreSQL full-text/trigram | Baseline keyword; kiểm tra đặc thù tiếng Việt |
| ML Worker | **Python + FastAPI + PyTorch/Transformers** | Chạy image/text embedding của cùng một image-text model |
| PDF/Text Extraction | Apache PDFBox + Java IO | Extract TXT/PDF có text trong Spring Boot |
| MCP Server | **Python + FastMCP (hoặc MCP Python SDK)** | Tools MCP, chuyển REST calls tới backend lõi qua HTTP |
| API Docs | springdoc-openapi / OpenAPI | API contract & Swagger UI |
| Container | Docker Compose | Chạy **core-backend**, **mcp-server**, **ml-worker**, **postgres**, **frontend** |
| Testing | JUnit 5, Mockito, Spring Boot Test, Testcontainers; pytest cho ML | Unit/integration/API/e2e; ML contract tests |

**Trade-off:** Python chỉ phụ trách **inference** (không xử lý authorization, metadata hoặc nghiệp vụ file). Với quy mô 6 tuần, không cần Kafka/RabbitMQ; Spring Boot điều phối scan jobs bất đồng bộ ở mức demo. Không bắt buộc GPU nếu bộ ảnh thử nghiệm vừa phải, nhưng phải benchmark và ghi cấu hình thực tế.

### 7.4. Quy ước định danh và mapping Java ↔ PostgreSQL

| Đối tượng | PostgreSQL | Java | JSON REST/MCP |
|---|---|---|---|
| File / user / connection / job nội bộ | `BIGINT` (PK/FK) | `Long` | Số nguyên (`1024`) |
| File ID do Google Drive/OneDrive cấp | `VARCHAR` hoặc `TEXT` | `String` | Chuỗi (`"1AbC..."`) |
| Định danh folder ở nguồn | `VARCHAR` hoặc `TEXT` | `String` | Chuỗi |
| Embedding | `vector(n)` | Mảng vector/driver pgvector | Không trả vector nguyên bản cho client theo mặc định |

Ví dụ JPA cho `FileRecord`:

```java
@Entity
@Table(name = "file_record", uniqueConstraints =
    @UniqueConstraint(columnNames = {"connection_id", "source_file_id"}))
public class FileRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "connection_id", nullable = false)
    private Long connectionId;

    @Column(name = "source_file_id", nullable = false)
    private String sourceFileId;  // Provider ID, không phải Long
}
```

SQL mẫu (rút gọn):

```sql
CREATE TABLE file_record (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    connection_id BIGINT NOT NULL REFERENCES provider_connection(id),
    source_file_id TEXT NOT NULL,
    source_parent_id TEXT,
    name TEXT NOT NULL,
    CONSTRAINT uq_file_source UNIQUE (connection_id, source_file_id)
);
```

**Lưu ý:** `AUDIT_LOG.file_id` có thể là `BIGINT` FK nếu yêu cầu giữ file record soft-delete; nếu cần lưu lịch sử sau khi hard-delete bản ghi thì dùng `BIGINT` snapshot không ràng buộc FK hoặc chính sách retention riêng. MVP ưu tiên soft-delete. Các truy vấn dùng `Long` tuyệt đối không nhầm với `source_file_id`. Nếu sau này client JavaScript làm việc với ID vượt `Number.MAX_SAFE_INTEGER`, chuyển **wire-format** sang chuỗi mà **vẫn giữ DB `BIGINT` / Java `Long`**.

### 7.5. Hợp đồng giữa Spring Boot và Python ML Worker

| Method | Endpoint nội bộ | Input | Output |
|---|---|---|---|
| `POST` | `/internal/v1/embeddings/image` | JPG/PNG (bytes/multipart) | `embedding`, `model_version`, `dimension` |
| `POST` | `/internal/v1/embeddings/text` | `{ "text": "món phở" }` | `embedding`, `model_version`, `dimension` |
| `GET` | `/health` | — | Health / model readiness |

- **Không công khai** các endpoint ML ra internet; chỉ Spring Boot được gọi qua mạng nội bộ có giới hạn truy cập.
- Khi indexing ảnh: Spring Boot đọc file từ connector → gửi nội dung cần thiết đến ML Worker → nhận embedding → lưu pgvector cùng `model_version`.
- Khi semantic search: Spring Boot gửi text query → nhận embedding → tìm cosine similarity trên các ảnh có model/version tương thích.
- Xử lý timeout, 4xx/5xx, worker down và sai dimension bằng lỗi có cấu trúc; không báo indexing thành công khi embedding thất bại. Hạn chế retry vô hạn với lỗi cố định.

---

## 8. Giao diện và hợp đồng API dự kiến

### 8.1. REST API (đề xuất)

| Method | Endpoint | Ý nghĩa |
|---|---|---|
| `GET` | `/api/v1/providers` | Danh sách kết nối/capabilities |
| `POST` | `/api/v1/providers/local` | Đăng ký thư mục local được phép |
| `GET` | `/api/v1/providers/google/oauth/start` | Bắt đầu OAuth (nếu dùng browser flow) |
| `GET` | `/api/v1/providers/google/oauth/callback` | Nhận callback OAuth, xác minh state |
| `DELETE` | `/api/v1/providers/{id}` | Ngắt kết nối |
| `GET` | `/api/v1/files` | Liệt kê theo `connection_id`, `parent_id`, pagination |
| `GET` | `/api/v1/files/{file_id}` | Metadata chi tiết |
| `GET` | `/api/v1/files/{file_id}/content` | Stream/download file |
| `POST` | `/api/v1/files` | Upload, multipart |
| `PATCH` | `/api/v1/files/{file_id}` | Đổi tên/metadata hỗ trợ |
| `DELETE` | `/api/v1/files/{file_id}` | Xóa/chuyển thùng rác theo xác nhận |
| `POST` | `/api/v1/connections/{id}/index-jobs` | Khởi tạo scan/index |
| `GET` | `/api/v1/index-jobs/{job_id}` | Trạng thái job |
| `GET` | `/api/v1/search` | Search với `q`, `mode`, filters, pagination |

**Ví dụ truy vấn:** `GET /api/v1/search?q=mon%20pho&mode=semantic&types=image/jpeg&connection_id=12`

**Ví dụ response (minh họa):** ID nội bộ (`file_id`) là JSON number tương ứng `Long`; định danh gốc của provider nếu trả ra sẽ là chuỗi.

```json
{
  "query": "món phở",
  "mode": "semantic",
  "results": [
    {
      "file_id": 1024,
      "name": "IMG_1045.jpg",
      "provider": "google_drive",
      "mime_type": "image/jpeg",
      "score": 0.82,
      "source_path": "/Food/IMG_1045.jpg"
    }
  ],
  "next_cursor": null
}
```

**Quy ước API:** các path parameter `{id}`, `{file_id}`, `{job_id}`, `connection_id` nhận số nguyên 64-bit dương (`Long`) và được kiểm tra ownership trước khi thao tác; `source_file_id` không dùng làm public path ID.

`score` chỉ nên được giải thích là độ tương đồng/xếp hạng tương đối, **không phải xác suất chính xác**.

### 8.2. MCP tools (đề xuất)

| Tool | Input chính | Output chính | Mức an toàn |
|---|---|---|---|
| `search_files` | query, mode, provider_ids, file_types, limit | danh sách kết quả | Read |
| `list_files` | connection_id, folder_id | thư mục/file | Read |
| `get_file_metadata` | file_id | metadata + capabilities | Read |
| `read_file` | file_id, max_chars | text nếu hỗ trợ | Read, giới hạn kích thước |
| `download_file` | file_id | link/tài nguyên truy cập có kiểm soát hoặc nội dung có giới hạn | Read, giới hạn dữ liệu |
| `delete_file` | file_id, confirmation/context | trạng thái thao tác | Destructive, cần xác nhận và kiểm quyền |

**Lưu ý bảo mật MCP:** Tool không được nhận `user_id` tùy ý rồi tin tưởng giá trị đó; identity cần được xác lập bởi cơ chế xác thực tin cậy. Với `delete_file`, server phải thực thi cơ chế xác nhận thực sự có thể kiểm chứng; một tham số boolean do agent tự gửi **không đủ**. Nếu chưa xây được luồng này, MVP chỉ xuất bản tools chỉ đọc, còn xóa được thực hiện và xác nhận trên Web UI.

### 8.3. Mã lỗi chuẩn hóa

- `401 UNAUTHENTICATED` / `403 ACCESS_DENIED`
- `404 FILE_NOT_FOUND` (không để lộ sự tồn tại file không có quyền)
- `409 CONFLICT` (file đã thay đổi, trùng tên, trạng thái không hợp lệ)
- `422 VALIDATION_ERROR`
- `429 PROVIDER_RATE_LIMITED`
- `502 PROVIDER_UNAVAILABLE`
- `501 UNSUPPORTED_OPERATION`

---

## 9. Workflow nghiệp vụ

### 9.1. Workflow ví dụ: tìm ảnh món phở bằng AI qua MCP

**Tiền điều kiện:** User đã kết nối Local và Google Drive, cho phép indexing; ảnh JPG/PNG đã được mô hình image-text tạo embedding; AI client có quyền dùng MCP tools đọc.

```mermaid
sequenceDiagram
  autonumber
  actor U as Người dùng
  participant A as AI Client
  participant M as MCP Server
  participant S as Search API
  participant V as Python FastAPI ML Worker
  participant D as PostgreSQL/pgvector
  participant P as File Provider

  Note over D,P: Trước đó: Indexer đã lấy metadata, đọc ảnh được phép và tạo image embedding
  U->>A: "Tìm ảnh món phở trong tất cả ổ lưu trữ"
  A->>M: tools/call search_files(query="món phở", mode="semantic")
  M->>S: GET /search?q=món phở&mode=semantic (user context)
  S->>V: POST /internal/v1/embeddings/text
  V-->>S: Text embedding + model_version
  S->>D: Vector similarity + filter ownership/provider
  D-->>S: Top-K file IDs, scores, source metadata
  S-->>M: Authorized results
  M-->>A: Tool result JSON
  A-->>U: Danh sách ảnh + nơi lưu trữ
  opt Người dùng muốn xem ảnh
    U->>A: "Mở ảnh đầu tiên"
    A->>M: get_file_metadata / download_file
    M->>S: Gọi file API có kiểm quyền
    S->>P: Đọc file được phép từ nguồn
    P-->>S: File/stream
    S-->>M: Kết quả có kiểm soát
    M-->>A: Nội dung/link khả dụng
  end
```

**Luồng chính:** (1) Nhập câu hỏi → (2) AI gọi MCP tool → (3) Search API tạo text embedding bằng model cùng không gian với image embedding → (4) truy vấn pgvector, lọc quyền → (5) trả ảnh từ mọi provider đã index → (6) UI/AI hiển thị nguồn và cho phép truy cập nội dung theo quyền.

**Luồng ngoại lệ:** provider mất kết nối → vẫn tìm metadata đã index nếu chính sách cho phép, nhưng phải cảnh báo nội dung có thể không mở được; mất quyền truy cập → không trả/không mở file; chưa index → thông báo chưa có dữ liệu và đề nghị chạy indexing; lỗi model → trả lỗi hoặc fallback keyword phù hợp.

### 9.2. Workflow indexing một file

```mermaid
flowchart TD
  A[User kích hoạt Scan / Sync] --> B[Indexer liệt kê file qua Connector]
  B --> C{File mới hoặc thay đổi?}
  C -- Không --> Z[Giữ index hiện tại]
  C -- Có --> D[Chuẩn hóa metadata / upsert]
  D --> E{Loại file?}
  E -- TXT / PDF có text --> F[Extract text]
  E -- JPG / PNG --> G[Spring Boot gọi Python ML Worker]
  E -- Khác --> H[Chỉ index metadata]
  F --> I[Lưu text index]
  G --> J[Lưu vector + model_version vào pgvector]
  H --> K[Đánh dấu indexed]
  I --> K
  J --> K
  K --> L[Cập nhật tiến độ job]
  Z --> L
  B --> M{File đã xóa tại nguồn?}
  M -- Có --> N[Loại khỏi kết quả / mark deleted]
  N --> L
```

### 9.3. Workflow thao tác xóa an toàn

```mermaid
flowchart TD
  A[Người dùng yêu cầu xóa] --> B[Kiểm tra đăng nhập và quyền]
  B --> C{Có quyền?}
  C -- Không --> X[Từ chối / audit]
  C -- Có --> D[Hiển thị rõ file, provider và ảnh hưởng]
  D --> E{User xác nhận qua kênh tin cậy?}
  E -- Không --> Y[Hủy thao tác]
  E -- Có --> F[Backend xác nhận phiên/intent và capability]
  F --> G[Connector gọi API xóa / trash]
  G --> H{Thành công?}
  H -- Có --> I[Cập nhật index + audit]
  H -- Không --> J[Trả lỗi an toàn + audit]
```

---

## 10. Kịch bản kiểm thử và tiêu chí nghiệm thu

### 10.1. Bộ acceptance tests tối thiểu

| TC | Liên quan | Đầu vào / thao tác | Kết quả mong đợi |
|---|---|---|---|
| AT-01 | FR-01, NFR-07 | Đăng ký thư mục local trong/ngoài allowlist | Hợp lệ thành công; ngoài allowlist bị từ chối |
| AT-02 | FR-02, FR-03 | Kết nối Google Drive qua OAuth | Provider hiển thị connected, liệt kê được file có quyền |
| AT-03 | FR-06–10 | Upload, list, rename, download file demo | File đúng nguồn, nội dung và metadata cập nhật |
| AT-04 | FR-11, FR-29 | Xóa file không có xác nhận/quyền | Không bị xóa, có audit/error |
| AT-05 | FR-13–19 | Index lần đầu rồi sửa/xóa file và re-sync | Index thêm/cập nhật/xóa đúng, không nhân bản |
| AT-06 | FR-21 | Tìm theo từ trong nội dung PDF/TXT | Trả file khớp, dẫn được về nguồn |
| AT-07 | FR-22 | Nhập "món phở" với bộ ảnh đã gắn ground truth | Ảnh phở xuất hiện trong Top-K theo tiêu chí đo được |
| AT-08 | FR-23–25 | Search với filter và tài khoản không có quyền | Lọc đúng; không rò rỉ metadata trái quyền |
| AT-09 | FR-28, FR-30 | MCP `search_files`/`read_file` bằng client | Schema đúng, output hợp lệ, không lộ secret |
| AT-10 | NFR-03, NFR-14 | Một file hỏng, restart service rồi retry job | Job có lỗi cụ thể, dữ liệu đã index không mất |
| AT-11 | IMPL-01–04 | Tạo file/connection/job rồi đọc qua REST và PostgreSQL | PK/FK là `BIGINT`, Java DTO/entity dùng `Long`, provider ID vẫn là `String` |
| AT-12 | IMPL-02–03, IMPL-05 | Tắt ML Worker khi search/index và gọi MCP | Lỗi có cấu trúc, không crash Spring Boot/MCP, không đánh dấu indexing thành công giả |

### 10.2. Phương pháp đánh giá định lượng

| Chỉ số | Phương pháp | Mục tiêu/đầu ra |
|---|---|---|
| Precision@K | Tỷ lệ kết quả đúng trong Top-K theo ground truth | Báo cáo @5 và @10, so sánh phương pháp |
| Recall@K | Tỷ lệ file liên quan được tìm trong Top-K | Báo cáo @5 và @10 |
| MRR / nDCG@K | Đo chất lượng thứ hạng nếu có nhãn relevance | Bảng đối chiếu keyword vs semantic (và hybrid nếu làm) |
| Search Latency p50/p95 | Chạy ít nhất 30 lần/query group sau warm-up | Đồ thị theo 100/500/1.000 file; chỉ rõ máy thử |
| Indexing Throughput | Đo số file/phút, thời gian toàn job | Theo nhóm file type và kích cỡ; 100/500/1.000 file là baseline; 10.000 nếu đủ tài nguyên |
| Synchronization Lag | Đo từ lúc thay đổi nguồn tới khi index phản ánh | Với MVP manual sync: đo từ khi bấm sync đến kết thúc |
| CPU/RAM | Monitoring trong khi index/search | Peak và trung bình theo cấu hình môi trường |
| MCP Success Rate | Tỷ lệ kịch bản gọi tool hợp lệ hoàn thành | Test thành công, lỗi và thiếu quyền |

**Thiết kế dữ liệu đánh giá:** tạo bộ demo có metadata đa dạng, tối thiểu 100 ảnh nhiều chủ đề (ví dụ món ăn, động vật, đồ vật, cảnh vật) với truy vấn và nhãn liên quan được con người gán; tài liệu TXT/PDF có nội dung xác định. Không dùng ảnh cá nhân nhạy cảm hoặc dữ liệu doanh nghiệp thật chưa được cho phép.

### 10.3. Definition of Done (DoD) cho MVP

- [ ] Local connector và Google Drive connector hoạt động trên dữ liệu demo được cấp phép.
- [ ] Có các chức năng duyệt, upload/download, rename và xử lý delete an toàn theo capability.
- [ ] Index metadata, TXT/PDF text và JPG/PNG embedding; re-sync xử lý thay đổi.
- [ ] Keyword search và semantic image search hoạt động, có bộ dữ liệu ground truth.
- [ ] Spring Boot REST API có OpenAPI; Python MCP Server chạy và kiểm thử bằng ít nhất một client.
- [ ] Demo end-to-end: kết nối → index → nhập truy vấn ảnh → nhận kết quả từ nhiều nguồn → mở file.
- [ ] PK/FK PostgreSQL `BIGINT` / Java `Long`; `source_file_id` giữ `String`; có test mapping/uniqueness.
- [ ] Python ML Worker được gọi từ Spring Boot qua HTTP và có test timeout/failure.
- [ ] Có test API/connector/security quan trọng, kết quả thực nghiệm và hướng dẫn chạy.
- [ ] Không commit secret; chuẩn bị `.env.example` và dữ liệu demo hợp pháp.

---

## 11. Kế hoạch triển khai trong 6 tuần

> Phân chia dưới đây theo **vai trò**, chưa mặc định số thành viên. Có thể gộp vai trò nếu nhóm ít người. Mỗi tuần phải có một bản demo/đầu ra kiểm tra được, tránh dồn tích hợp đến cuối kỳ.

| Tuần | Mục tiêu | Công việc chính | Deliverables / Mốc nghiệm thu | Vai trò chính |
|---|---|---|---|---|
| **W1** | Khởi động & thiết kế | Chốt SRS/MVP; thiết kế `BIGINT` PK/`Long` mapping, provider IDs dạng `String`; Java 21/Spring Boot skeleton, Python MCP skeleton, Python FastAPI health, OAuth spike, Compose/CI | SRS v1.1, ERD/DDL, API/ML contracts, 3 service skeletons khởi chạy | BA/PM, Java Backend, ML/MCP, QA |
| **W2** | Quản lý file cơ bản | Spring Security + Google OAuth2, Java connector interface, Local và Google Drive adapters, Spring REST file APIs, JPA entities Long, Explorer UI | Demo 2 nguồn + list/download/upload; unit/integration test JPA/connector | Java Backend, Frontend, QA |
| **W3** | Index và keyword search | Spring Boot async jobs, rescan, idempotent upsert, PDFBox/TXT extraction, PostgreSQL keyword search, ML Worker contract tests | Demo index → keyword search từ 2 nguồn; test Long IDs, rescan/idempotency | Java Backend, QA, ML |
| **W4** | Semantic image search | Python FastAPI image/text encoder, Spring HTTP client + timeout/errors, pgvector SQL, pipeline image indexing, benchmark | Demo text-to-image search E2E từ Java, Precision@K baseline | ML/Python, Java Backend, Frontend |
| **W5** | MCP & tích hợp | Python MCP tools → Spring REST, truyền user context an toàn, read/search integration, delete an toàn hoặc MCP read-only, contract/e2e tests | AI client → Python MCP → Spring Boot → PostgreSQL/ML; security/API/e2e tests | Python MCP, QA, Frontend |
| **W6** | Ổn định, đo lường, báo cáo | Test lỗi ML Worker, tuning latency/index, benchmark Java/ML resource usage, Docker Compose 5 containers, README và slides | Release MVP, test report, benchmark, demo và báo cáo cuối | Toàn nhóm; QA/PM điều phối |

### 11.1. WBS cấp 2 (theo workstream)

```mermaid
flowchart TD
  P[UniFile AI - 6 tuần]
  P --> A[1. Requirements & Design]
  P --> B[2. Connector & File API]
  P --> C[3. Indexing & Search]
  P --> D[4. ML Image Retrieval]
  P --> E[5. MCP Integration]
  P --> F[6. QA, DevOps, Reporting]
  A --> A1[SRS / BIGINT ERD / API contracts]
  B --> B1[Spring Boot: Local + Drive / CRUD]
  C --> C1[Spring Boot: Metadata + Full-text + Jobs]
  D --> D1[Python Worker + Java pgvector integration]
  E --> E1[Python MCP Tools + AuthZ + E2E]
  F --> F1[Tests / CI / Benchmarks / Demo]
```

### 11.2. Phụ thuộc và đường găng dự kiến

```mermaid
flowchart LR
  W1[W1: Contract & Skeleton] --> W2[W2: Providers / Files]
  W2 --> W3[W3: Indexing]
  W3 --> W4[W4: Semantic Search]
  W4 --> W5[W5: MCP E2E]
  W5 --> W6[W6: Stabilization]
  W1 --> UI[Frontend tiến hành song song]
  UI --> W5
  W1 --> TEST[QA chuẩn bị test data/ground truth]
  TEST --> W4
```

Python MCP Server nên dựng skeleton ngay W1, nhưng tích hợp E2E trên kết quả search ổn định thực hiện W5. Frontend và test data triển khai song song để giảm rủi ro đường găng.

### 11.3. Đề xuất phân vai khi nhóm có 4 người (ví dụ, điều chỉnh khi biết nhân sự)

| Vai trò | Phụ trách chính | Hỗ trợ |
|---|---|---|
| Thành viên A — PM/Java Backend | SRS/API, Spring Boot services, Spring Security | Python MCP |
| Thành viên B — Java Backend/Connector | Local/Google Drive adapters, JPA Long entities, file operations, sync | Security |
| Thành viên C — ML/Search | Python FastAPI embeddings, model testing, pgvector benchmark | Java ML integration contract |
| Thành viên D — Frontend/QA | Web UI, e2e test, automation, báo cáo/demo | Python MCP client tests |

**Nguyên tắc:** Code review chéo, mỗi module có người phụ trách rõ và người backup. Với nhóm ít hơn 4 người, cắt OneDrive, OCR, hybrid ranking trước khi cắt security/test.

---

## 12. Rủi ro và phương án ứng phó

| ID | Rủi ro | Xác suất / tác động (ước lượng) | Phương án giảm thiểu |
|---|---|---|---|
| R-01 | OAuth/Google API scope, quota hoặc xét duyệt chặn thao tác | Trung bình / Cao | Spike tích hợp W1; giới hạn scope, dùng tài khoản demo; có fallback read-only cloud |
| R-02 | API provider không thống nhất capabilities | Cao / Trung bình | Capability flags và lỗi `UNSUPPORTED_OPERATION`; không giả định full CRUD |
| R-03 | ML model không tốt với tiếng Việt | Trung bình / Cao | Benchmark thử W1–W2; so sánh truy vấn Việt/Anh, chọn multilingual model phù hợp |
| R-04 | Indexing ảnh chậm/tốn RAM | Trung bình / Trung bình | Batch nhỏ, cache model, giới hạn file size, xử lý async |
| R-05 | Search trả kết quả không liên quan | Trung bình / Cao | Ground truth, đo P@K/Recall@K, bổ sung ranking/filter |
| R-06 | Lộ dữ liệu file qua API/MCP | Trung bình / Rất cao | Ownership check trung tâm, permission tests, read-only tools mặc định |
| R-07 | Local path traversal/symlink escape | Trung bình / Cao | Canonicalize path, kiểm tra root allowlist cả trước lẫn sau resolve |
| R-08 | Quá nhiều chức năng trong 6 tuần | Cao / Cao | Freeze scope W1; thực hiện MUST trước; chuyển OneDrive/OCR/video sang Stretch |
| R-09 | Job sync bị ngắt tạo dữ liệu stale | Trung bình / Trung bình | Idempotent upsert, status/error log, retry/re-index |
| R-10 | Không có bộ dữ liệu đánh giá | Trung bình / Cao | Chuẩn bị ảnh/tài liệu và nhãn truy vấn từ W1 |
| R-11 | Giao tiếp Spring Boot ↔ Python ML Worker lỗi / timeout / sai vector dimension | Trung bình / Cao | Chốt OpenAPI contract W1; integration tests W3–W4; health/readiness, timeout, retry hữu hạn, model_version |
| R-12 | Nhầm `Long` ID nội bộ với chuỗi ID cloud provider | Trung bình / Trung bình | Đặt tên rõ `id` vs `source_file_id`; unit tests unique `(connection_id, source_file_id)`; mapping và SQL review |

---

## 13. Traceability & quản lý thay đổi

### 13.1. Ma trận truy vết rút gọn

| Mục tiêu | Yêu cầu | Kiểm thử | Mốc |
|---|---|---|---|
| Quản lý đa nguồn | FR-01–12 | AT-01–04 | W2 |
| Lập chỉ mục | FR-13–20 | AT-05, AT-10 | W3–W4 |
| Tìm kiếm thông minh | FR-21–26 | AT-06–08 | W3–W4 |
| Tích hợp AI | FR-27–31 | AT-09, AT-04 | W5 |
| Trải nghiệm người dùng | FR-32–35 | UI/e2e | W2–W6 |
| An toàn và ổn định | NFR-03–14 | Security/reliability tests | Xuyên suốt |

### 13.2. Quy trình thay đổi yêu cầu

Mọi thay đổi sau W1 phải ghi **mô tả, lý do, độ ưu tiên, tác động thời gian/kỹ thuật/test**, được nhóm và giảng viên (nếu tác động lớn) thống nhất trước khi cập nhật SRS, backlog và kế hoạch tuần. Ưu tiên cắt Stretch thay vì thêm bắt buộc khi không còn thời gian.

---

## 14. Các quyết định cần xác nhận với giảng viên/nhóm

1. Có bắt buộc cả **Local + Google Drive + OneDrive** trong demo hay **Local + Google Drive** đủ để chứng minh multi-source?
2. Quản lý file có yêu cầu **full CRUD trên mọi provider** hay chỉ thao tác provider hỗ trợ?
3. Mục tiêu ML bắt buộc chỉ là **tìm ảnh bằng text** hay còn phải OCR/video?
4. Có yêu cầu tích hợp **Google Photos** trong demo không, và nguồn ảnh sẽ được lựa chọn/cấp quyền theo cách nào?
5. MCP có cần thao tác ghi/xóa hay **read/search tools** là đủ?
6. Đề tài yêu cầu triển khai trên **máy local**, server cloud hay cả hai?
7. Nhóm có bao nhiêu thành viên, kỹ năng và môi trường máy GPU/CPU ra sao?
8. Hình thức đánh giá ưu tiên **demo tính năng**, **nghiên cứu retrieval** hay **cả hai**?

---

## 15. Kịch bản demo cuối kỳ (5–8 phút, đề xuất)

1. Mở Web UI, hiển thị Local và Google Drive đã kết nối.
2. Upload một file TXT/PDF và một ảnh vào hai nguồn khác nhau.
3. Chạy indexing, cho thấy job status và số file đã lập chỉ mục.
4. Tìm tên/từ khóa xuất hiện trong nội dung tài liệu; mở đúng file.
5. Nhập "món phở", tìm ảnh có tên `IMG_xxx.jpg` trên ít nhất một nguồn, hiển thị source và score.
6. Mở AI client, gọi MCP tool tìm ảnh/tài liệu tương tự; kiểm chứng kết quả nhất quán với API.
7. Chứng minh một trường hợp kiểm tra quyền hoặc thao tác không được hỗ trợ bị từ chối.
8. Trình bày nhanh benchmark tìm kiếm, throughput indexing và hạn chế còn tồn tại.

---

## 16. Hướng mở rộng sau MVP

- **Intelligent Multimodal Search:** ảnh tương tự, video keyframes, audio transcript, tìm theo timestamp.
- **Hybrid Search & Re-ranking:** keyword + vector + reranker, cải thiện độ chính xác.
- **AI File Management Agent:** gợi ý phân loại thư mục, tìm trùng lặp, sắp xếp file có kiểm duyệt.
- **Permission-aware RAG:** hỏi đáp trên tài liệu từ nhiều nguồn, dẫn chứng file, kiểm soát quyền tài liệu.
- **Enterprise Connector Platform:** OneDrive/SharePoint/NAS/Dropbox và ACL synchronization.
- **Incremental Event-driven Indexing:** provider webhook/delta, queue, retry, observability, scale-out.
- **Local Agent Desktop:** quản lý thư mục máy người dùng khác máy chủ qua kênh xác thực an toàn.

## Phụ lục A. Lịch sử chỉnh sửa

| Phiên bản | Ngày | Nội dung |
|---|---|---|
| 1.0 | 17/11/2026 | Bản SRS ban đầu; backend đề xuất Python FastAPI; mô hình dữ liệu UUID |
| 1.1 | 19/11/2026 | Chuyển core backend sang Java 21 + Spring Boot; MCP Server sử dụng Python (FastMCP / MCP SDK); Python FastAPI xử lý ML Worker; toàn bộ ID nội bộ chuyển sang BIGINT/Long; cập nhật kiến trúc, ERD, API, workflow, kế hoạch 6 tuần, kiểm thử và rủi ro |

---

## 17. Tóm tắt chốt phạm vi

**MVP đề xuất:** **Java Spring Boot Unified File Management Service** (Local + Google Drive, file operations, indexing, keyword/semantic image search, REST API) **+ Python MCP Server độc lập** (search/read tools, an toàn quyền truy cập), cùng **Python FastAPI ML Worker** (image/text embeddings) và **Web File Explorer** tối giản. PostgreSQL dùng khóa chính **`BIGINT`/Java `Long`**, giữ provider IDs dạng chuỗi. Thành công được chứng minh bằng luồng **kết nối → index → tìm kiếm đa nguồn → truy cập file qua UI/MCP** và kết quả đo lường thực nghiệm.

**Ưu tiên:** Chất lượng abstraction và search là năng lực lõi; MCP là lớp mở hệ thống cho AI, không phải nơi chứa nghiệp vụ quản lý file.
