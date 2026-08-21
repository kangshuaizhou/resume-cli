package com.resume.cli.service;

import com.resume.cli.dto.ResumeStructDTO;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HeuristicScoreServiceTest {

    private final HeuristicScoreService service = new HeuristicScoreService();

    @Test
    void analyze_matchesJdSkills_andFlagsMissing() {
        ResumeStructDTO resume = ResumeStructDTO.builder()
                .name("张三")
                .skills(List.of("Java", "Spring Boot", "Docker", "MySQL"))
                .education(List.of(ResumeStructDTO.EducationItem.builder()
                        .school("浙大").major("CS").degree("本科").build()))
                .experience(List.of(ResumeStructDTO.ExperienceItem.builder()
                        .company("Acme")
                        .title("Backend")
                        .startTime("2021-01")
                        .endTime("2024-01")
                        .description("Spring Boot microservice and OCR pipeline")
                        .build()))
                .yearsOfExperience(3.0)
                .build();

        String jd = """
                要求 Java Spring Boot Docker Kubernetes
                本科及以上，3年以上经验
                有 OCR / 大模型 API 经验优先
                """;

        var h = service.analyze(resume, jd);
        assertTrue(h.overallScore() >= 50);
        assertTrue(h.matchedSkills().stream().anyMatch(s -> s.contains("java") || s.contains("spring")));
        assertTrue(h.missingSkills().stream().anyMatch(s -> s.contains("kubernetes")));
        assertFalse(h.evidence().isEmpty());
        assertTrue(h.confidence() > 0.3);
    }

    @Test
    void extractRequiredSkills_fromChineseJd() {
        var skills = service.extractRequiredSkills("熟悉 Spring Boot、Docker，了解 RAG 与 Prompt 工程");
        assertTrue(skills.contains("spring boot") || skills.stream().anyMatch(s -> s.contains("spring")));
        assertTrue(skills.contains("docker"));
        assertTrue(skills.contains("rag") || skills.contains("prompt"));
    }
}
