package com.unifile.core.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * Trích xuất văn bản thuần túy từ TXT/code/markup và PDF (dùng Apache PDFBox).
 */
@Component
public class TextExtractor {

    private static final int MAX_BYTES = 5 * 1024 * 1024; // 5MB
    private static final int MAX_CHARS = 500_000;

    private static final Set<String> TEXT_EXTENSIONS = Set.of(
        "txt", "md", "csv", "json", "xml", "yml", "yaml", "log",
        "java", "py", "ts", "tsx", "js", "jsx", "sql", "html", "css"
    );

    public boolean isSupported(String fileName, String mimeType) {
        if (isPdf(fileName, mimeType)) {
            return true;
        }
        if (StringUtils.hasText(mimeType) && (
            mimeType.startsWith("text/")
                || mimeType.equalsIgnoreCase("application/json")
                || mimeType.equalsIgnoreCase("application/xml")
        )) {
            return true;
        }
        String ext = getExtension(fileName);
        return TEXT_EXTENSIONS.contains(ext);
    }

    public String extract(InputStream inputStream, String fileName, String mimeType) throws IOException {
        byte[] bytes = inputStream.readNBytes(MAX_BYTES);
        String raw;
        if (isPdf(fileName, mimeType)) {
            try (PDDocument document = Loader.loadPDF(bytes)) {
                PDFTextStripper stripper = new PDFTextStripper();
                raw = stripper.getText(document);
            }
        } else {
            raw = new String(bytes, StandardCharsets.UTF_8);
        }

        // PostgreSQL TEXT không cho phép ký tự NUL (\u0000)
        String sanitized = raw.replace("\u0000", "").trim();
        if (sanitized.length() > MAX_CHARS) {
            return sanitized.substring(0, MAX_CHARS);
        }
        return sanitized;
    }

    private boolean isPdf(String fileName, String mimeType) {
        if (StringUtils.hasText(mimeType) && mimeType.equalsIgnoreCase("application/pdf")) {
            return true;
        }
        return "pdf".equals(getExtension(fileName));
    }

    private String getExtension(String fileName) {
        if (!StringUtils.hasText(fileName)) {
            return "";
        }
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).toLowerCase();
    }
}
