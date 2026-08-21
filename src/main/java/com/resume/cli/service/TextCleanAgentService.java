package com.resume.cli.service;

import com.resume.cli.prompt.CleanPrompt;
import com.resume.cli.util.LogUtil;
import org.springframework.stereotype.Service;

/**
 * AI 文本清洗 Agent：降噪、去页眉页脚、规范化。
 */
@Service
public class TextCleanAgentService {

    private final MultiModelAiClient aiClient;
    private final LogUtil logUtil;

    public TextCleanAgentService(MultiModelAiClient aiClient, LogUtil logUtil) {
        this.aiClient = aiClient;
        this.logUtil = logUtil;
    }

    public String clean(String rawText, boolean mock) {
        if (mock) {
            logUtil.step("清洗Agent", "Mock 模式：本地规则清洗");
            return localClean(rawText);
        }
        logUtil.step("清洗Agent", "调用大模型清洗文本（可能需要 1～3 分钟，请勿关闭窗口）");
        MultiModelAiClient.AiResponse resp = aiClient.chat(
                CleanPrompt.SYSTEM, CleanPrompt.user(rawText), "text-clean");
        String cleaned = resp.content() == null ? "" : resp.content().trim();
        return cleaned.isBlank() ? localClean(rawText) : cleaned;
    }

    private String localClean(String raw) {
        if (raw == null) return "";
        return raw
                .replaceAll("[\\t\\x0B\\f\\r]+", " ")
                .replaceAll(" *\\n *", "\n")
                .replaceAll("\\n{3,}", "\n\n")
                .replaceAll(" {2,}", " ")
                .trim();
    }
}
