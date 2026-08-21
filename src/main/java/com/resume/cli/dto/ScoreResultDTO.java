package com.resume.cli.dto;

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
 * JD 匹配打分结果。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScoreResultDTO {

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

    /** 智能权重：技能权重（AI 根据 JD 动态给出，三者之和约 1.0） */
    private Double skillWeight;
    private Double experienceWeight;
    private Double educationWeight;

    @NotBlank
    private String comment;

    @NotNull
    @Builder.Default
    private List<String> interviewQuestions = new ArrayList<>();
}
