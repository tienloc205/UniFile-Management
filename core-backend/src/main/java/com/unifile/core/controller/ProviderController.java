package com.unifile.core.controller;

import com.unifile.core.dto.ProviderDtos;
import com.unifile.core.service.ProviderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/providers")
@RequiredArgsConstructor
@Tag(name = "Providers", description = "Quản lý kết nối nguồn lưu trữ (Local Folder, Google Drive)")
public class ProviderController {

    private final ProviderService providerService;

    // Trong MVP tạm thời dùng demo user_id = 1L
    private Long getCurrentUserId() {
        return 1L;
    }

    @GetMapping
    @Operation(summary = "Liệt kê danh sách các nguồn lưu trữ đã kết nối")
    public ResponseEntity<List<ProviderDtos.ProviderResponse>> listProviders() {
        return ResponseEntity.ok(providerService.listProviders(getCurrentUserId()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lấy thông tin chi tiết một nguồn lưu trữ")
    public ResponseEntity<ProviderDtos.ProviderResponse> getProvider(
        @Parameter(description = "ID nội bộ của kết nối (Long)") @PathVariable Long id
    ) {
        return ResponseEntity.ok(providerService.getProvider(getCurrentUserId(), id));
    }

    @PostMapping("/local")
    @Operation(summary = "Đăng ký thư mục lưu trữ cục bộ (Local Storage)")
    public ResponseEntity<ProviderDtos.ProviderResponse> registerLocal(
        @Valid @RequestBody ProviderDtos.RegisterLocalProviderRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(providerService.registerLocalProvider(getCurrentUserId(), request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Ngắt kết nối một nguồn lưu trữ")
    public ResponseEntity<Void> disconnect(
        @Parameter(description = "ID nội bộ của kết nối (Long)") @PathVariable Long id
    ) {
        providerService.disconnectProvider(getCurrentUserId(), id);
        return ResponseEntity.noContent().build();
    }
}
