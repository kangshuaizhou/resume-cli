package com.resume.cli.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * JD 匹配打分结果（v2：混合打分 + 技能缺口 + 证据链）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScoreResultDTO {

    /** 输出协议版本 */
    @Builder.Default
    private String schemaVersion = "2.0";

    /** hybrid | llm | heuristic | mock */
    private String scoringMode;

    @NotNull
    @Min(0)
    @Max(100)
    private Integer overallScore;

    @NotNull
    @Min(0)
    @Max(100)
    private Integer skillScore;

    @NotNull
    @Min(0)
    @Max(100)
    private Integer experienceScore;

    @NotNull
    @Min(0)
    @Max(100)
    private Integer educationScore;

    /** 本地启发式总分（可解释） */
    @Min(0)
    @Max(100)
    private Integer heuristicScore;

    /** 大模型原始总分 */
    @Min(0)
    @Max(100)
    private Integer llmScore;

    /** 混合时 LLM 权重 */
    private Double blendAlpha;

    /** 结果置信度 0-1（启发式覆盖度与证据完整度综合） */
    @Min(0)
    @Max(1)
    private Double confidence;

    private Double skillWeight;
    private Double experienceWeight;
    private Double educationWeight;

    @NotBlank
    private String comment;

    @NotNull
    @Builder.Default
    private List<String> interviewQuestions = new ArrayList<>();

    /** JD 要求中已命中的技能 */
    @NotNull
    @Builder.Default
    private List<String> matchedSkills = new ArrayList<>();

    /** JD 要求中缺失的技能 */
    @NotNull
    @Builder.Default
    private List<String> missingSkills = new ArrayList<>();

    /** 评分证据：维度 + 结论 + 简历原文摘录 */
    @Valid
    @NotNull
    @Builder.Default
    private List<EvidenceItem> evidence = new ArrayList<>();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EvidenceItem {
        /** skill | experience | education | overall */
        private String dimension;
        private String claim;
        private String quote;
    }
}
