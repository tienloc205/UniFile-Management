package com.unifile.core.dto;

import com.unifile.core.domain.enums.ProviderType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;

public class SearchDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Kết quả tìm kiếm đa nguồn")
    public static class SearchResponse {
        private String query;
        private String mode;
        private int total;
        private List<SearchResultItem> results;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Một tệp khớp kết quả tìm kiếm")
    public static class SearchResultItem {
        private Long fileId;
        private Long connectionId;
        private ProviderType providerType;
        private String providerName;
        private String name;
        private String mimeType;
        private Long sizeBytes;
        private String pathOrUrl;
        private OffsetDateTime modifiedAt;
        private Boolean isDirectory;
        private Double score;
        private String snippet;
    }
}
