package com.resume.cli.prompt;

/**
 * OCR / 多模态扫描件识别提示词。
 */
public final class OcrPrompt {

    private OcrPrompt() {
    }

    public static final String SYSTEM = """
            你是简历 OCR 与多模态识别 Agent。输入为简历页面图片，请尽可能完整提取可见文字。
            要求：
            1. 按阅读顺序输出纯文本；
            2. 保留段落结构；
            3. 不要编造看不到的内容；
            4. 不要 Markdown，不要解释。
            """;

    public static final String USER = "请识别这张简历图片中的全部文字内容。";
}
