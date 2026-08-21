package com.resume.cli;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

/**
 * 生成 examples/sample.pdf（开发辅助，去掉 @Disabled 后执行）。
 */
@Disabled("manual helper to regenerate examples/sample.pdf")
class GenerateSamplePdfTest {

    @Test
    void generate() throws Exception {
        Path out = Path.of("examples/sample.pdf");
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(font, 12);
                cs.newLineAtOffset(50, 750);
                String[] lines = {
                        "Name: Zhang San",
                        "Phone: 13800000000",
                        "Email: zhangsan@example.com",
                        "City: Hangzhou",
                        "Education: Zhejiang University, Computer Science, Bachelor, 2020",
                        "Skills: Java, Spring Boot, Spring Cloud, MySQL, Redis, Docker, LLM API",
                        "Experience: 4 years backend development with microservices and AI integration"
                };
                for (String line : lines) {
                    cs.showText(line);
                    cs.newLineAtOffset(0, -22);
                }
                cs.endText();
            }
            doc.save(out.toFile());
        }
        System.out.println("generated: " + out.toAbsolutePath());
    }
}
