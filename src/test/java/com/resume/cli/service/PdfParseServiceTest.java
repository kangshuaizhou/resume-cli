package com.resume.cli.service;

import com.resume.cli.config.OcrConfig;
import com.resume.cli.exception.InvalidPdfException;
import com.resume.cli.util.FileUtil;
import com.resume.cli.util.LogUtil;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class PdfParseServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void parse_extractsTextFromSamplePdf() {
        Path sample = Path.of("examples/sample.pdf");
        assertTrue(sample.toFile().exists(), "examples/sample.pdf 应存在");

        OcrConfig ocr = new OcrConfig();
        ocr.setEnabled(false);
        PdfParseService service = new PdfParseService(
                new FileUtil(), new LogUtil(), ocr, Mockito.mock(MultiModelAiClient.class));

        String text = service.parse(sample.toString());
        assertNotNull(text);
        assertTrue(text.length() > 20);
        assertTrue(text.toLowerCase().contains("zhang") || text.contains("张"));
    }

    @Test
    void parse_emptyTextPdf_throws() throws Exception {
        Path emptyPdf = tempDir.resolve("empty.pdf");
        try (PDDocument doc = new PDDocument()) {
            doc.addPage(new PDPage());
            doc.save(emptyPdf.toFile());
        }

        OcrConfig ocr = new OcrConfig();
        ocr.setEnabled(false);
        ocr.setEmptyTextThreshold(20);
        PdfParseService service = new PdfParseService(
                new FileUtil(), new LogUtil(), ocr, Mockito.mock(MultiModelAiClient.class));

        assertThrows(InvalidPdfException.class, () -> service.parse(emptyPdf.toString()));
    }

    @Test
    void parse_readablePdf_ok() throws Exception {
        Path pdf = tempDir.resolve("ok.pdf");
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(font, 12);
                cs.newLineAtOffset(50, 700);
                cs.showText("Hello Resume CLI Candidate Name Alice");
                cs.endText();
            }
            doc.save(pdf.toFile());
        }

        OcrConfig ocr = new OcrConfig();
        ocr.setEnabled(false);
        ocr.setEmptyTextThreshold(10);
        PdfParseService service = new PdfParseService(
                new FileUtil(), new LogUtil(), ocr, Mockito.mock(MultiModelAiClient.class));
        String text = service.parse(pdf.toString());
        assertTrue(text.contains("Alice"));
    }
}
