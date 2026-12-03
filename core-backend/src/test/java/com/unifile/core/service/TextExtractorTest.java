package com.unifile.core.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class TextExtractorTest {

    private final TextExtractor extractor = new TextExtractor();

    @Test
    void extractsPlainTextAndStripsNullBytes() throws IOException {
        assertTrue(extractor.isSupported("notes.txt", "text/plain"));
        String input = "Hop dong\u0000 thue nha 2026";
        String out = extractor.extract(
            new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)),
            "notes.txt",
            "text/plain"
        );
        assertEquals("Hop dong thue nha 2026", out);
    }

    @Test
    void extractsTextFromPdfUsingPdfBox() throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                cs.newLineAtOffset(50, 700);
                cs.showText("UniFile PDF Indexing Test");
                cs.endText();
            }
            doc.save(baos);
        }

        String out = extractor.extract(
            new ByteArrayInputStream(baos.toByteArray()),
            "contract.pdf",
            "application/pdf"
        );
        assertTrue(out.contains("UniFile PDF Indexing Test"));
    }

    @Test
    void throwsOnCorruptedPdf() {
        byte[] garbage = "not a real pdf".getBytes(StandardCharsets.UTF_8);
        assertThrows(IOException.class, () -> extractor.extract(
            new ByteArrayInputStream(garbage),
            "broken.pdf",
            "application/pdf"
        ));
    }
}
