package com.resume.cli.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 同一简历 vs 多个 JD 的对比结果（雷达图数据源）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompareResultDTO {

    @Builder.Default
    private String schemaVersion = "2.0";

    private String resumePath;
    private String candidateName;

    @Builder.Default
    private List<JdScoreItem> items = new ArrayList<>();

    /** 推荐岗位（最高 overall） */
    private String recommendedJd;
    private Integer recommendedScore;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class JdScoreItem {
        private String jdPath;
        private String jdTitle;
        private ScoreResultDTO score;
    }
}
