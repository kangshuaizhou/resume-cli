package com.resume.cli.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 批量排名结果。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RankResultDTO {

    @Builder.Default
    private String schemaVersion = "2.0";

    private String jdPath;

    private int candidateCount;

    @Builder.Default
    private List<RankItem> rankings = new ArrayList<>();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RankItem {
        private int rank;
        private String name;
        private String pdfPath;
        private ScoreResultDTO score;
    }
}
