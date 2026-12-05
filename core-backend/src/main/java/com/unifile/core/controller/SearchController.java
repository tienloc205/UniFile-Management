package com.unifile.core.controller;

import com.unifile.core.domain.enums.ProviderType;
import com.unifile.core.dto.SearchDtos;
import com.unifile.core.service.SearchService;
import com.unifile.core.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/search")
@RequiredArgsConstructor
@Tag(name = "Search", description = "Tìm kiếm tệp đa nguồn theo tên, metadata và văn bản trích xuất")
public class SearchController {

    private final SearchService searchService;
    private final UserService userService;

    private Long getCurrentUserId() {
        return userService.getCurrentUserId();
    }

    @GetMapping
    @Operation(summary = "Tìm kiếm tệp theo từ khóa trên tất cả nguồn lưu trữ đang hoạt động")
    public ResponseEntity<SearchDtos.SearchResponse> searchFiles(
        @Parameter(description = "Từ khóa tìm kiếm") @RequestParam("q") String q,
        @Parameter(description = "Chế độ tìm kiếm: keyword hoặc semantic") @RequestParam(defaultValue = "keyword") String mode,
        @Parameter(description = "Lọc theo loại nguồn: LOCAL, GOOGLE_DRIVE") @RequestParam(required = false) ProviderType provider,
        @Parameter(description = "Lọc theo ID kết nối provider") @RequestParam(required = false) Long connectionId,
        @Parameter(description = "Lọc theo định dạng/MIME (vd: pdf, text, image, application/pdf)") @RequestParam(required = false) String types,
        @Parameter(description = "Số kết quả tối đa") @RequestParam(defaultValue = "20") int limit
    ) {
        return ResponseEntity.ok(
            searchService.search(getCurrentUserId(), q, mode, provider, connectionId, types, limit)
        );
    }
}
