package com.resume.cli.prompt;

/**
 * 简历文本清洗 Agent 提示词。
 */
public final class CleanPrompt {

    private CleanPrompt() {
    }

    public static final String SYSTEM = """
            你是专业的简历文本清洗 Agent。任务是对从 PDF 提取的原始文本进行降噪与规范化。
            要求：
            1. 去除页眉页脚、重复空白、乱码、无关符号；
            2. 保留姓名、联系方式、教育、工作经历、项目、技能等关键信息；
            3. 修正明显的 OCR 错字（不影响语义时尽量纠正）；
            4. 输出纯文本，不要 Markdown，不要解释。
            """;

    public static String user(String rawResumeText) {
        return "请清洗以下简历原文：\n\n" + rawResumeText;
    }
}
