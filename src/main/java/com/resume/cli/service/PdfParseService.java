package com.resume.cli.service;

import com.resume.cli.config.OcrConfig;
import com.resume.cli.exception.InvalidPdfException;
import com.resume.cli.prompt.OcrPrompt;
import com.resume.cli.util.FileUtil;
import com.resume.cli.util.LogUtil;
import net.sourceforge.tess4j.Tesseract;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;

/**
 * PDF 文本解析 + 扫描件 OCR / 多模态大模型补全。
 */
@Service
public class PdfParseService {

    private final FileUtil fileUtil;
    private final LogUtil logUtil;
    private final OcrConfig ocrConfig;
    private final MultiModelAiClient aiClient;

    public PdfParseService(FileUtil fileUtil, LogUtil logUtil, OcrConfig ocrConfig, MultiModelAiClient aiClient) {
        this.fileUtil = fileUtil;
        this.logUtil = logUtil;
        this.ocrConfig = ocrConfig;
        this.aiClient = aiClient;
    }

    public String parse(String pdfPath) {
        Path path = fileUtil.requirePdf(pdfPath);
        logUtil.step("PDF解析", "读取文件 " + path);
        try (PDDocument doc = Loader.loadPDF(path.toFile())) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(doc);
            if (text != null) {
                text = text.trim();
            }
            if (text != null && text.length() >= ocrConfig.getEmptyTextThreshold()) {
                logUtil.step("PDF解析", "提取文本成功，长度=" + text.length());
                return text;
            }
            if (!ocrConfig.isEnabled()) {
                throw InvalidPdfException.emptyText(path.toString());
            }
            logUtil.step("OCR", "文本过少(" + (text == null ? 0 : text.length()) + ")，启动扫描件识别");
            String ocrText = ocrAndVision(doc);
            if (ocrText == null || ocrText.isBlank()) {
                throw InvalidPdfException.emptyText(path.toString());
            }
            logUtil.step("OCR", "识别成功，长度=" + ocrText.length());
            return ocrText.trim();
        } catch (InvalidPdfException e) {
            throw e;
        } catch (Throwable e) {
            throw InvalidPdfException.unreadable(path.toString(), e.getMessage());
        }
    }

    private String ocrAndVision(PDDocument doc) throws Exception {
        StringBuilder sb = new StringBuilder();
        PDFRenderer renderer = new PDFRenderer(doc);
        int pages = Math.min(doc.getNumberOfPages(), 5);
        for (int i = 0; i < pages; i++) {
            BufferedImage image = renderer.renderImageWithDPI(i, 200, ImageType.RGB);
            String pageText = tryTessOcr(image);
            if (pageText == null || pageText.isBlank()) {
                pageText = tryVision(image);
            }
            if (pageText != null && !pageText.isBlank()) {
                sb.append(pageText).append("\n");
            }
        }
        return sb.toString();
    }

    private String tryTessOcr(BufferedImage image) {
        try {
            Tesseract tesseract = new Tesseract();
            tesseract.setLanguage(ocrConfig.getLanguage());
            String text = tesseract.doOCR(image);
            if (text != null && text.trim().length() >= 20) {
                logUtil.step("OCR", "Tesseract 本地识别成功");
                return text;
            }
        } catch (Throwable e) {
            // Tess4J 在缺少 tessdata 时可能抛 Error，必须兜住避免进程崩溃
            logUtil.warn("Tesseract OCR 不可用，将尝试多模态模型: " + e.getMessage());
        }
        return null;
    }

    private String tryVision(BufferedImage image) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(image, "png", baos);
            MultiModelAiClient.AiResponse resp = aiClient.chatWithVision(
                    OcrPrompt.SYSTEM, OcrPrompt.USER, baos.toByteArray(), "ocr-vision");
            return resp.content();
        } catch (Exception e) {
            logUtil.warn("多模态 Vision OCR 失败: " + e.getMessage());
            return null;
        }
    }
}
