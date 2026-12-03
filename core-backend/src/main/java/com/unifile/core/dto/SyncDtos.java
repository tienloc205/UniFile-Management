package com.unifile.core.dto;

import com.unifile.core.domain.enums.ProviderType;
import com.unifile.core.domain.enums.SyncJobStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;

public class SyncDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Thông tin trạng thái và tiến độ một Sync Job")
    public static class SyncJobResponse {
        private Long id;
        private Long connectionId;
        private ProviderType providerType;
        private String displayName;
        private SyncJobStatus status;
        private Integer scannedCount;
        private Integer indexedCount;
        private Integer failedCount;
        private OffsetDateTime startedAt;
        private OffsetDateTime completedAt;
        private OffsetDateTime createdAt;
        private List<IndexErrorResponse> errors;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Chi tiết lỗi ở từng file trong quá trình indexing")
    public static class IndexErrorResponse {
        private Long id;
        private String sourceFileId;
        private String errorCode;
        private String errorMessage;
        private OffsetDateTime createdAt;
    }
}
