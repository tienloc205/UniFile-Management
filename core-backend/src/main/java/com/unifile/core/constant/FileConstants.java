package com.unifile.core.constant;

import java.util.Set;

/**
 * Hằng số xử lý tệp, trích xuất văn bản và phân loại định dạng.
 */
public final class FileConstants {

    private FileConstants() {
    }

    public static final int MAX_EXTRACT_BYTES = 5 * 1024 * 1024; // 5MB
    public static final int MAX_EXTRACT_CHARS = 500_000;

    public static final Set<String> TEXT_EXTENSIONS = Set.of(
        "txt", "md", "csv", "json", "xml", "yml", "yaml", "log",
        "java", "py", "ts", "tsx", "js", "jsx", "sql", "html", "css"
    );

    public static final Set<String> IMAGE_EXTENSIONS = Set.of(
        "jpg", "jpeg", "png", "webp", "jfif"
    );

    public static final Set<String> IMAGE_MIME_TYPES = Set.of(
        "image/jpeg", "image/jpg", "image/jfif", "image/png", "image/webp"
    );
}
