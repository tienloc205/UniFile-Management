package com.unifile.core.controller;

import com.unifile.core.dto.FileDtos;
import com.unifile.core.service.FileService;
import com.unifile.core.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/files")
@RequiredArgsConstructor
@Tag(name = "Files", description = "Quản lý file đa nguồn: duyệt thư mục, xem metadata, tải lên, tải xuống, đổi tên, xóa")
public class FileController {

    private final FileService fileService;
    private final UserService userService;

    private Long getCurrentUserId() {
        return userService.getCurrentUserId();
    }

    @GetMapping
    @Operation(summary = "Duyệt danh sách file/thư mục theo connectionId và thư mục cha")
    public ResponseEntity<List<FileDtos.FileItemResponse>> listFiles(
        @Parameter(description = "ID kết nối provider (Long)") @RequestParam Long connectionId,
        @Parameter(description = "ID thư mục cha của provider (String, để trống nếu duyệt root)") @RequestParam(required = false) String parentId,
        @Parameter(description = "Số trang (tùy chọn, bắt đầu từ 0)") @RequestParam(required = false) Integer page,
        @Parameter(description = "Số mục mỗi trang (mặc định 50 khi bật phân trang)") @RequestParam(required = false) Integer size
    ) {
        List<FileDtos.FileItemResponse> all = fileService.listFiles(getCurrentUserId(), connectionId, parentId);
        if (page != null && page >= 0) {
            int pageSize = (size != null && size > 0) ? size : 50;
            int from = Math.min(page * pageSize, all.size());
            int to = Math.min(from + pageSize, all.size());
            return ResponseEntity.ok(all.subList(from, to));
        }
        return ResponseEntity.ok(all);
    }

    @GetMapping("/{fileId}")
    @Operation(summary = "Lấy thông tin metadata chi tiết của một file")
    public ResponseEntity<FileDtos.FileItemResponse> getFileMetadata(
        @Parameter(description = "ID nội bộ của file (Long)") @PathVariable Long fileId
    ) {
        return ResponseEntity.ok(fileService.getFileMetadata(getCurrentUserId(), fileId));
    }

    @GetMapping("/{fileId}/content")
    @Operation(summary = "Tải xuống hoặc stream nội dung file")
    public ResponseEntity<Resource> downloadContent(
        @Parameter(description = "ID nội bộ của file (Long)") @PathVariable Long fileId
    ) {
        FileDtos.FileItemResponse metadata = fileService.getFileMetadata(getCurrentUserId(), fileId);
        Resource resource = fileService.downloadFileContent(getCurrentUserId(), fileId);

        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
        if (metadata.getMimeType() != null) {
            try {
                mediaType = MediaType.parseMediaType(metadata.getMimeType());
            } catch (Exception ignored) {}
        }

        return ResponseEntity.ok()
            .contentType(mediaType)
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + metadata.getName() + "\"")
            .body(resource);
    }

    @GetMapping("/{fileId}/text")
    @Operation(summary = "Đọc nội dung văn bản (TXT/PDF đã trích xuất) phục vụ AI/MCP")
    public ResponseEntity<java.util.Map<String, Object>> getFileText(
        @Parameter(description = "ID nội bộ của file (Long)") @PathVariable Long fileId,
        @Parameter(description = "Số ký tự tối đa (mặc định 10000, tối đa 50000)") @RequestParam(defaultValue = "10000") int maxChars
    ) {
        return ResponseEntity.ok(fileService.extractFileText(getCurrentUserId(), fileId, maxChars));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Tải file lên thư mục được phép")
    public ResponseEntity<FileDtos.FileItemResponse> uploadFile(
        @Parameter(description = "ID kết nối provider (Long)") @RequestParam Long connectionId,
        @Parameter(description = "ID thư mục cha của provider (String, để trống nếu ở root)") @RequestParam(required = false) String parentId,
        @Parameter(description = "File đính kèm tải lên") @RequestPart("file") MultipartFile file
    ) {
        FileDtos.FileItemResponse response = fileService.uploadFile(getCurrentUserId(), connectionId, parentId, file);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PatchMapping("/{fileId}")
    @Operation(summary = "Đổi tên file")
    public ResponseEntity<FileDtos.FileItemResponse> renameFile(
        @Parameter(description = "ID nội bộ của file (Long)") @PathVariable Long fileId,
        @RequestBody FileDtos.RenameFileRequest request
    ) {
        return ResponseEntity.ok(fileService.renameFile(getCurrentUserId(), fileId, request.getNewName()));
    }

    @DeleteMapping("/{fileId}")
    @Operation(summary = "Xóa file hoặc chuyển thùng rác (yêu cầu confirm=true)")
    public ResponseEntity<Void> deleteFile(
        @Parameter(description = "ID nội bộ của file (Long)") @PathVariable Long fileId,
        @RequestBody(required = false) FileDtos.DeleteFileRequest request
    ) {
        Boolean confirm = request != null && Boolean.TRUE.equals(request.getConfirm());
        fileService.deleteFile(getCurrentUserId(), fileId, confirm);
        return ResponseEntity.noContent().build();
    }
}
