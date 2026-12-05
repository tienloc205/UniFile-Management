package com.unifile.core.controller;

import com.unifile.core.dto.SyncDtos;
import com.unifile.core.service.SyncService;
import com.unifile.core.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Sync & Indexing", description = "Quản lý job quét, trích xuất văn bản và đồng bộ lại chỉ mục")
public class SyncController {

    private final SyncService syncService;
    private final UserService userService;

    private Long getCurrentUserId() {
        return userService.getCurrentUserId();
    }

    @PostMapping("/providers/{connectionId}/sync")
    @Operation(summary = "Khởi chạy job đồng bộ và lập chỉ mục cho một nguồn lưu trữ")
    public ResponseEntity<SyncDtos.SyncJobResponse> startSync(
        @Parameter(description = "ID kết nối provider (Long)") @PathVariable Long connectionId
    ) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
            .body(syncService.startSync(getCurrentUserId(), connectionId));
    }

    @GetMapping("/providers/{connectionId}/jobs")
    @Operation(summary = "Liệt kê lịch sử các job đồng bộ gần nhất của một nguồn")
    public ResponseEntity<List<SyncDtos.SyncJobResponse>> listJobs(
        @Parameter(description = "ID kết nối provider (Long)") @PathVariable Long connectionId
    ) {
        return ResponseEntity.ok(syncService.listJobsByConnection(getCurrentUserId(), connectionId));
    }

    @GetMapping("/jobs/{jobId}")
    @Operation(summary = "Xem chi tiết trạng thái, tiến độ và danh sách lỗi của Sync Job")
    public ResponseEntity<SyncDtos.SyncJobResponse> getJob(
        @Parameter(description = "ID của Sync Job (Long)") @PathVariable Long jobId
    ) {
        return ResponseEntity.ok(syncService.getJob(getCurrentUserId(), jobId));
    }
}
