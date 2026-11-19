package com.unifile.core.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

public class FileDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Thông tin chi tiết file hoặc thư mục")
    public static class FileItemResponse {
        @Schema(description = "ID nội bộ (Long)", example = "1024")
        private Long id;

        @Schema(description = "ID kết nối provider", example = "1")
        private Long connectionId;

        @Schema(description = "Tên loại provider", example = "LOCAL")
        private String providerType;

        @Schema(description = "ID gốc do provider cấp (String)", example = "docs/report.pdf")
        private String sourceFileId;

        @Schema(description = "ID thư mục cha gốc (String)", example = "docs")
        private String sourceParentId;

        @Schema(description = "Tên file hoặc thư mục", example = "report.pdf")
        private String name;

        @Schema(description = "MIME type", example = "application/pdf")
        private String mimeType;

        @Schema(description = "Kích thước byte", example = "1048576")
        private Long sizeBytes;

        @Schema(description = "Đường dẫn hoặc URL", example = "/data/local-storage/docs/report.pdf")
        private String pathOrUrl;

        @Schema(description = "Thời gian sửa đổi cuối")
        private OffsetDateTime modifiedAt;

        @Schema(description = "Là thư mục hay file")
        private Boolean isDirectory;

        @Schema(description = "Trạng thái đã bị xóa")
        private Boolean deleted;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Yêu cầu đổi tên file")
    public static class RenameFileRequest {
        @Schema(description = "Tên mới của file kèm phần mở rộng", example = "new_report.pdf")
        private String newName;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Yêu cầu xác nhận xóa file")
    public static class DeleteFileRequest {
        @Schema(description = "Xác nhận xóa (true)", example = "true")
        private Boolean confirm;
    }
}
