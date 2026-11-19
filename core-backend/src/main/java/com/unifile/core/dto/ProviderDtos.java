package com.unifile.core.dto;

import com.unifile.core.domain.enums.ProviderStatus;
import com.unifile.core.domain.enums.ProviderType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.Map;

public class ProviderDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Yêu cầu đăng ký Local Storage Provider")
    public static class RegisterLocalProviderRequest {
        @NotBlank(message = "Tên hiển thị không được để trống")
        @Schema(description = "Tên hiển thị nguồn dữ liệu", example = "Ổ tài liệu cá nhân")
        private String displayName;

        @NotBlank(message = "Đường dẫn thư mục không được để trống")
        @Schema(description = "Đường dẫn tuyệt đối thư mục local", example = "d:/data/documents hoặc /data/local-storage")
        private String rootPath;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Thông tin chi tiết kết nối Provider")
    public static class ProviderResponse {
        @Schema(description = "ID nội bộ (Long)", example = "1")
        private Long id;

        @Schema(description = "Loại provider", example = "LOCAL")
        private ProviderType providerType;

        @Schema(description = "Tên hiển thị", example = "Ổ tài liệu cá nhân")
        private String displayName;

        @Schema(description = "Trạng thái kết nối", example = "ACTIVE")
        private ProviderStatus status;

        @Schema(description = "Đường dẫn gốc (nếu là LOCAL)", example = "/data/local-storage")
        private String rootPath;

        @Schema(description = "Các tính năng provider hỗ trợ")
        private Map<String, Object> capabilities;

        @Schema(description = "Thời gian tạo")
        private OffsetDateTime createdAt;

        @Schema(description = "Thời gian cập nhật")
        private OffsetDateTime updatedAt;
    }
}
