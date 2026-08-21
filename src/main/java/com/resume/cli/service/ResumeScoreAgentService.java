package com.resume.cli.service;

import com.resume.cli.config.AiModelConfig;
import com.resume.cli.config.ScoreConfig;
import com.resume.cli.dto.ResumeStructDTO;
import com.resume.cli.dto.ScoreResultDTO;
import com.resume.cli.exception.AiApiFailException;
import com.resume.cli.prompt.ScorePrompt;
import com.resume.cli.util.JsonSchemaUtil;
import com.resume.cli.util.LogUtil;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 混合打分 Agent：本地启发式（可解释） + LLM（语义判断） + 证据链合并。
 */
@Service
public class ResumeScoreAgentService {

    private final MultiModelAiClient aiClient;
    private final JsonSchemaUtil jsonSchemaUtil;
    private final AiModelConfig aiModelConfig;
    private final ScoreConfig scoreConfig;
    private final HeuristicScoreService heuristicScoreService;
    private final LogUtil logUtil;
    private final VectorRagCacheService ragCacheService;
    private final MetricsService metricsService;

    public ResumeScoreAgentService(MultiModelAiClient aiClient,
                                   JsonSchemaUtil jsonSchemaUtil,
                                   AiModelConfig aiModelConfig,
                                   ScoreConfig scoreConfig,
                                   HeuristicScoreService heuristicScoreService,
                                   LogUtil logUtil,
                                   VectorRagCacheService ragCacheService,
                                   MetricsService metricsService) {
        this.aiClient = aiClient;
        this.jsonSchemaUtil = jsonSchemaUtil;
        this.aiModelConfig = aiModelConfig;
        this.scoreConfig = scoreConfig;
        this.heuristicScoreService = heuristicScoreService;
        this.logUtil = logUtil;
        this.ragCacheService = ragCacheService;
        this.metricsService = metricsService;
    }

    public ScoreResultDTO score(ResumeStructDTO resume, String jdText, boolean mock) {
        long start = System.currentTimeMillis();
        String resumeJson = jsonSchemaUtil.toPrettyJson(resume);
        String cacheKey = resumeJson + "||" + jdText;

        ScoreResultDTO cached = ragCacheService.getScore(cacheKey);
        if (cached != null) {
            logUtil.step("打分Agent", "命中本地缓存，跳过 AI 调用");
            metricsService.recordScore("cache", cached.getOverallScore(), System.currentTimeMillis() - start, true);
            return cached;
        }

        HeuristicScoreService.HeuristicBreakdown heuristic = heuristicScoreService.analyze(resume, jdText);
        logUtil.step("启发式打分", "overall=" + heuristic.overallScore()
                + " skill=" + heuristic.skillScore()
                + " matched=" + heuristic.matchedSkills().size()
                + "/" + heuristic.requiredSkillCount());

        ScoreResultDTO result;
        if (mock) {
            logUtil.step("打分Agent", "Mock 模式：预置 LLM 结果 + 启发式混合");
            result = mergeHybrid(loadMock(), heuristic, "mock");
        } else {
            result = callLlmAndMerge(resumeJson, jdText, heuristic);
        }

        ragCacheService.putScore(cacheKey, resume, result);
        metricsService.recordScore(result.getScoringMode(), result.getOverallScore(),
                System.currentTimeMillis() - start, false);
        logUtil.step("打分Agent", "评分完成 overall=" + result.getOverallScore()
                + " mode=" + result.getScoringMode()
                + " confidence=" + result.getConfidence());
        return result;
    }

    private ScoreResultDTO callLlmAndMerge(String resumeJson, String jdText,
                                           HeuristicScoreService.HeuristicBreakdown heuristic) {
        String hints = scoreConfig.isInjectHeuristicHints() ? formatHints(heuristic) : "";
        logUtil.step("打分Agent", "调用大模型进行 JD 匹配评分（请稍候）");
        String lastOutput = null;
        String lastError = null;
        int maxRetry = aiModelConfig.getJsonRepairRetries();
        for (int attempt = 0; attempt <= maxRetry; attempt++) {
            try {
                MultiModelAiClient.AiResponse resp;
                if (attempt == 0) {
                    resp = aiClient.chat(ScorePrompt.SYSTEM, ScorePrompt.user(resumeJson, jdText, hints), "score");
                } else {
                    logUtil.step("打分Agent", "JSON 修复重试 #" + attempt + "，原因: " + lastError);
                    resp = aiClient.chat(ScorePrompt.SYSTEM,
                            ScorePrompt.repair(lastOutput, lastError), "score-repair");
                }
                lastOutput = resp.content();
                String json = jsonSchemaUtil.extractAndRepairJson(lastOutput);
                ScoreResultDTO dto = jsonSchemaUtil.parseAndValidate(json, ScoreResultDTO.class);
                return mergeHybrid(dto, heuristic, "hybrid");
            } catch (AiApiFailException e) {
                lastError = e.getMessage();
                if (attempt >= maxRetry) {
                    logUtil.warn("LLM 打分失败，降级为纯启发式: " + lastError);
                    return fromHeuristicOnly(heuristic);
                }
            } catch (Exception e) {
                lastError = e.getMessage();
                if (attempt >= maxRetry) {
                    logUtil.warn("LLM 打分异常，降级为纯启发式: " + lastError);
                    return fromHeuristicOnly(heuristic);
                }
            }
        }
        return fromHeuristicOnly(heuristic);
    }

    private ScoreResultDTO mergeHybrid(ScoreResultDTO llm, HeuristicScoreService.HeuristicBreakdown h, String mode) {
        applyWeightedOverallIfNeeded(llm);

        llm.setLlmScore(llm.getOverallScore());
        llm.setHeuristicScore(h.overallScore());
        llm.setBlendAlpha(scoreConfig.getLlmBlendAlpha());
        llm.setScoringMode(mode);
        llm.setSchemaVersion("2.0");

        // 技能命中以启发式为准（可复现）
        if (llm.getMatchedSkills() == null || llm.getMatchedSkills().isEmpty()) {
            llm.setMatchedSkills(new ArrayList<>(h.matchedSkills()));
        } else {
            llm.setMatchedSkills(mergeUnique(h.matchedSkills(), llm.getMatchedSkills()));
        }
        llm.setMissingSkills(new ArrayList<>(h.missingSkills()));

        // 证据：启发式在前，模型补充在后
        List<ScoreResultDTO.EvidenceItem> evidence = new ArrayList<>(h.evidence());
        if (llm.getEvidence() != null) {
            for (ScoreResultDTO.EvidenceItem e : llm.getEvidence()) {
                if (e != null && e.getClaim() != null) {
                    evidence.add(e);
                }
            }
        }
        llm.setEvidence(evidence);

        // 维度分：技能用启发式校准，经验/学历取加权平均
        double alpha = scoreConfig.getLlmBlendAlpha();
        int blendedSkill = blend(llm.getSkillScore(), h.skillScore(), alpha);
        int blendedExp = blend(llm.getExperienceScore(), h.experienceScore(), alpha);
        int blendedEdu = blend(llm.getEducationScore(), h.educationScore(), alpha);
        llm.setSkillScore(blendedSkill);
        llm.setExperienceScore(blendedExp);
        llm.setEducationScore(blendedEdu);

        if (llm.getSkillWeight() == null) llm.setSkillWeight(h.skillWeight());
        if (llm.getExperienceWeight() == null) llm.setExperienceWeight(h.experienceWeight());
        if (llm.getEducationWeight() == null) llm.setEducationWeight(h.educationWeight());

        if (scoreConfig.isBlendOverall()) {
            int blendedOverall = blend(llm.getLlmScore(), h.overallScore(), alpha);
            // 也按权重重算一版，取平均，减少极端值
            int weighted = weightedOverall(llm);
            llm.setOverallScore(clamp((blendedOverall + weighted) / 2));
        } else {
            applyWeightedOverallIfNeeded(llm);
        }

        double conf = h.confidence();
        if (llm.getConfidence() != null) {
            conf = (conf + llm.getConfidence()) / 2.0;
        }
        if (evidence.size() >= 3) {
            conf = Math.min(1.0, conf + 0.05);
        }
        llm.setConfidence(round2(conf));

        if (llm.getInterviewQuestions() == null) {
            llm.setInterviewQuestions(new ArrayList<>());
        }
        return llm;
    }

    private ScoreResultDTO fromHeuristicOnly(HeuristicScoreService.HeuristicBreakdown h) {
        return ScoreResultDTO.builder()
                .schemaVersion("2.0")
                .scoringMode("heuristic")
                .overallScore(h.overallScore())
                .skillScore(h.skillScore())
                .experienceScore(h.experienceScore())
                .educationScore(h.educationScore())
                .heuristicScore(h.overallScore())
                .llmScore(null)
                .blendAlpha(0.0)
                .confidence(round2(h.confidence()))
                .skillWeight(h.skillWeight())
                .experienceWeight(h.experienceWeight())
                .educationWeight(h.educationWeight())
                .comment("大模型不可用，已降级为本地启发式评分。命中技能 "
                        + h.matchedSkills().size() + " 项，缺失 "
                        + h.missingSkills().size() + " 项。建议补齐："
                        + String.join("、", h.missingSkills().stream().limit(5).toList()))
                .interviewQuestions(List.of(
                        "请结合岗位要求，说明你最匹配的 2-3 项技能与项目证据。",
                        "针对缺失技能，你是否有可迁移的相关实践？"
                ))
                .matchedSkills(new ArrayList<>(h.matchedSkills()))
                .missingSkills(new ArrayList<>(h.missingSkills()))
                .evidence(new ArrayList<>(h.evidence()))
                .build();
    }

    private static String formatHints(HeuristicScoreService.HeuristicBreakdown h) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("heuristic_overall", h.overallScore());
        map.put("heuristic_skill", h.skillScore());
        map.put("heuristic_experience", h.experienceScore());
        map.put("heuristic_education", h.educationScore());
        map.put("years_of_experience_est", h.yearsOfExperience());
        map.put("matched_skills", h.matchedSkills());
        map.put("missing_skills", h.missingSkills());
        return map.toString();
    }

    private void applyWeightedOverallIfNeeded(ScoreResultDTO dto) {
        Integer w = weightedOverall(dto);
        if (w != null) {
            dto.setOverallScore(w);
        }
    }

    private Integer weightedOverall(ScoreResultDTO dto) {
        Double sw = dto.getSkillWeight();
        Double ew = dto.getExperienceWeight();
        Double edw = dto.getEducationWeight();
        if (sw == null || ew == null || edw == null
                || dto.getSkillScore() == null || dto.getExperienceScore() == null || dto.getEducationScore() == null) {
            return dto.getOverallScore();
        }
        double sum = sw + ew + edw;
        if (sum <= 0) {
            return dto.getOverallScore();
        }
        return clamp((int) Math.round(
                (dto.getSkillScore() * sw + dto.getExperienceScore() * ew + dto.getEducationScore() * edw) / sum));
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

    private static int blend(Integer llm, int heuristic, double alpha) {
        int l = llm == null ? heuristic : llm;
        alpha = Math.max(0, Math.min(1, alpha));
        return clamp((int) Math.round(l * alpha + heuristic * (1 - alpha)));
    }

    private static List<String> mergeUnique(List<String> a, List<String> b) {
        LinkedHashMap<String, Boolean> map = new LinkedHashMap<>();
        if (a != null) a.forEach(x -> map.put(x, true));
        if (b != null) b.forEach(x -> map.put(x, true));
        return new ArrayList<>(map.keySet());
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(100, v));
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
