package com.resume.cli.exception;

/**
 * PDF 无效 / 无法读取 / 文本为空等解析异常。
 */
public class InvalidPdfException extends ResumeCliException {

    public InvalidPdfException(String message) {
        super("INVALID_PDF", message);
    }

    public static InvalidPdfException notPdf(String path) {
        return new InvalidPdfException("文件不是 PDF: " + path);
    }

    public static InvalidPdfException unreadable(String path, String detail) {
        return new InvalidPdfException("PDF 无法读取: " + path + (detail == null ? "" : " (" + detail + ")"));
    }

    public static InvalidPdfException emptyText(String path) {
        return new InvalidPdfException("PDF 文本为空: " + path + "（可能是空白页或扫描件识别失败）");
    }
}
