package com.unifile.core.service;

import com.unifile.core.constant.FileConstants;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Trích xuất văn bản thuần túy từ TXT/code/markup và PDF (dùng Apache PDFBox).
 */
@Component
public class TextExtractor {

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
        return FileConstants.TEXT_EXTENSIONS.contains(ext);
    }

    public String extract(InputStream inputStream, String fileName, String mimeType) throws IOException {
        byte[] bytes = inputStream.readNBytes(FileConstants.MAX_EXTRACT_BYTES);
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
        if (sanitized.length() > FileConstants.MAX_EXTRACT_CHARS) {
            return sanitized.substring(0, FileConstants.MAX_EXTRACT_CHARS);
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
