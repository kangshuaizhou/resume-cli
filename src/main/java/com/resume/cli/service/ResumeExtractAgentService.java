package com.resume.cli.service;

import com.resume.cli.config.AiModelConfig;
import com.resume.cli.dto.ResumeStructDTO;
import com.resume.cli.exception.AiApiFailException;
import com.resume.cli.prompt.ExtractPrompt;
import com.resume.cli.util.JsonSchemaUtil;
import com.resume.cli.util.LogUtil;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

/**
 * 结构化抽取 Agent：JSON Schema 校验 + 自动修复重试。
 */
@Service
public class ResumeExtractAgentService {

    private final MultiModelAiClient aiClient;
    private final JsonSchemaUtil jsonSchemaUtil;
    private final AiModelConfig aiModelConfig;
    private final LogUtil logUtil;

    public ResumeExtractAgentService(MultiModelAiClient aiClient,
                                     JsonSchemaUtil jsonSchemaUtil,
                                     AiModelConfig aiModelConfig,
                                     LogUtil logUtil) {
        this.aiClient = aiClient;
        this.jsonSchemaUtil = jsonSchemaUtil;
        this.aiModelConfig = aiModelConfig;
        this.logUtil = logUtil;
    }

    public ResumeStructDTO extract(String cleanedText, boolean mock) {
        if (mock) {
            logUtil.step("抽取Agent", "Mock 模式：读取预置 JSON");
            return loadMock();
        }
        logUtil.step("抽取Agent", "调用大模型结构化抽取（请稍候）");
        String lastOutput = null;
        String lastError = null;
        int maxRetry = aiModelConfig.getJsonRepairRetries();
        for (int attempt = 0; attempt <= maxRetry; attempt++) {
            try {
                MultiModelAiClient.AiResponse resp;
                if (attempt == 0) {
                    resp = aiClient.chat(ExtractPrompt.SYSTEM, ExtractPrompt.user(cleanedText), "extract");
                } else {
                    logUtil.step("抽取Agent", "JSON 修复重试 #" + attempt + "，原因: " + lastError);
                    resp = aiClient.chat(ExtractPrompt.SYSTEM,
                            ExtractPrompt.repair(lastOutput, lastError), "extract-repair");
                }
                lastOutput = resp.content();
                String json = jsonSchemaUtil.extractAndRepairJson(lastOutput);
                ResumeStructDTO dto = jsonSchemaUtil.parseAndValidate(json, ResumeStructDTO.class);
                logUtil.step("抽取Agent", "抽取成功: " + dto.getName());
                return dto;
            } catch (AiApiFailException e) {
                lastError = e.getMessage();
                if (attempt >= maxRetry) {
                    throw e;
                }
            } catch (Exception e) {
                lastError = e.getMessage();
                if (attempt >= maxRetry) {
                    throw AiApiFailException.format(lastError);
                }
            }
        }
        throw AiApiFailException.format("结构化抽取失败");
    }

    private ResumeStructDTO loadMock() {
        try {
            ClassPathResource resource = new ClassPathResource("mock/resume-struct.json");
            String json = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            return jsonSchemaUtil.parseAndValidate(jsonSchemaUtil.extractAndRepairJson(json), ResumeStructDTO.class);
        } catch (Exception e) {
            throw AiApiFailException.format("加载 Mock 数据失败: " + e.getMessage());
        }
    }
}
