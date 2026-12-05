package com.unifile.core.dto;

import com.unifile.core.domain.enums.ConnectionRole;
import com.unifile.core.domain.enums.ProviderStatus;
import com.unifile.core.domain.enums.ProviderType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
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

        @Schema(description = "Vai trò của người dùng hiện tại trên kết nối này", example = "OWNER")
        private ConnectionRole myRole;

        @Schema(description = "Email chủ sở hữu kết nối", example = "owner@gmail.com")
        private String ownerEmail;

        @Schema(description = "Thời gian tạo")
        private OffsetDateTime createdAt;

        @Schema(description = "Thời gian cập nhật")
        private OffsetDateTime updatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AddMemberRequest {
        @NotBlank(message = "Email thành viên không được để trống")
        @Email(message = "Email không hợp lệ")
        private String email;

        @NotNull(message = "Vai trò không được để trống")
        private ConnectionRole role;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateMemberRoleRequest {
        @NotNull(message = "Vai trò không được để trống")
        private ConnectionRole role;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConnectionMemberResponse {
        private Long id;
        private Long userId;
        private String email;
        private String displayName;
        private ConnectionRole role;
        private OffsetDateTime createdAt;
    }
}
