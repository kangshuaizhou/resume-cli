package com.resume.cli.service;

import com.resume.cli.config.AiModelConfig;
import com.resume.cli.dto.ResumeStructDTO;
import com.resume.cli.dto.ScoreResultDTO;
import com.resume.cli.exception.AiApiFailException;
import com.resume.cli.prompt.ScorePrompt;
import com.resume.cli.util.JsonSchemaUtil;
import com.resume.cli.util.LogUtil;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

/**
 * JD 匹配打分推理 Agent（智能动态权重）。
 */
@Service
public class ResumeScoreAgentService {

    private final MultiModelAiClient aiClient;
    private final JsonSchemaUtil jsonSchemaUtil;
    private final AiModelConfig aiModelConfig;
    private final LogUtil logUtil;
    private final VectorRagCacheService ragCacheService;

    public ResumeScoreAgentService(MultiModelAiClient aiClient,
                                   JsonSchemaUtil jsonSchemaUtil,
                                   AiModelConfig aiModelConfig,
                                   LogUtil logUtil,
                                   VectorRagCacheService ragCacheService) {
        this.aiClient = aiClient;
        this.jsonSchemaUtil = jsonSchemaUtil;
        this.aiModelConfig = aiModelConfig;
        this.logUtil = logUtil;
        this.ragCacheService = ragCacheService;
    }

    public ScoreResultDTO score(ResumeStructDTO resume, String jdText, boolean mock) {
        String resumeJson = jsonSchemaUtil.toPrettyJson(resume);
        String cacheKey = resumeJson + "||" + jdText;

        ScoreResultDTO cached = ragCacheService.getScore(cacheKey);
        if (cached != null) {
            logUtil.step("打分Agent", "命中本地缓存，跳过 AI 调用");
            return cached;
        }

        if (mock) {
            logUtil.step("打分Agent", "Mock 模式：读取预置打分 JSON");
            ScoreResultDTO mockResult = loadMock();
            ragCacheService.putScore(cacheKey, resume, mockResult);
            return mockResult;
        }

        logUtil.step("打分Agent", "调用大模型进行 JD 匹配评分（请稍候）");
        String lastOutput = null;
        String lastError = null;
        int maxRetry = aiModelConfig.getJsonRepairRetries();
        for (int attempt = 0; attempt <= maxRetry; attempt++) {
            try {
                MultiModelAiClient.AiResponse resp;
                if (attempt == 0) {
                    resp = aiClient.chat(ScorePrompt.SYSTEM, ScorePrompt.user(resumeJson, jdText), "score");
                } else {
                    logUtil.step("打分Agent", "JSON 修复重试 #" + attempt + "，原因: " + lastError);
                    resp = aiClient.chat(ScorePrompt.SYSTEM,
                            ScorePrompt.repair(lastOutput, lastError), "score-repair");
                }
                lastOutput = resp.content();
                String json = jsonSchemaUtil.extractAndRepairJson(lastOutput);
                ScoreResultDTO dto = jsonSchemaUtil.parseAndValidate(json, ScoreResultDTO.class);
                applyWeightedOverallIfNeeded(dto);
                ragCacheService.putScore(cacheKey, resume, dto);
                logUtil.step("打分Agent", "评分完成 overall=" + dto.getOverallScore());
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
        throw AiApiFailException.format("打分失败");
    }

    /** 若模型未按权重汇总，则本地按权重重算总分。 */
    private void applyWeightedOverallIfNeeded(ScoreResultDTO dto) {
        Double sw = dto.getSkillWeight();
        Double ew = dto.getExperienceWeight();
        Double edw = dto.getEducationWeight();
        if (sw == null || ew == null || edw == null) {
            return;
        }
        double sum = sw + ew + edw;
        if (sum <= 0) {
            return;
        }
        int weighted = (int) Math.round(
                (dto.getSkillScore() * sw + dto.getExperienceScore() * ew + dto.getEducationScore() * edw) / sum);
        weighted = Math.max(0, Math.min(100, weighted));
        dto.setOverallScore(weighted);
    }

    private ScoreResultDTO loadMock() {
        try {
            ClassPathResource resource = new ClassPathResource("mock/score-result.json");
            String json = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            return jsonSchemaUtil.parseAndValidate(jsonSchemaUtil.extractAndRepairJson(json), ScoreResultDTO.class);
        } catch (Exception e) {
            throw AiApiFailException.format("加载 Mock 打分数据失败: " + e.getMessage());
        }
    }
}
