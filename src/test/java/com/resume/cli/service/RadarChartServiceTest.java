package com.resume.cli.service;

import com.resume.cli.dto.CompareResultDTO;
import com.resume.cli.dto.ScoreResultDTO;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RadarChartServiceTest {

    @Test
    void renderSvg_containsPolygonsAndLegend() {
        CompareResultDTO compare = CompareResultDTO.builder()
                .candidateName("张三")
                .items(List.of(
                        CompareResultDTO.JdScoreItem.builder()
                                .jdTitle("全栈")
                                .score(ScoreResultDTO.builder()
                                        .overallScore(80).skillScore(85).experienceScore(70)
                                        .educationScore(75).confidence(0.8)
                                        .comment("x").interviewQuestions(List.of("q")).build())
                                .build(),
                        CompareResultDTO.JdScoreItem.builder()
                                .jdTitle("后端")
                                .score(ScoreResultDTO.builder()
                                        .overallScore(70).skillScore(75).experienceScore(80)
                                        .educationScore(70).confidence(0.7)
                                        .comment("y").interviewQuestions(List.of("q")).build())
                                .build()
                ))
                .build();

        String svg = new RadarChartService().renderSvg(compare);
        assertTrue(svg.contains("<svg"));
        assertTrue(svg.contains("polygon"));
        assertTrue(svg.contains("全栈") || svg.contains("后端"));
    }
}
