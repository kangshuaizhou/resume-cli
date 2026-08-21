package com.resume.cli;

import com.resume.cli.dto.ResumeStructDTO;
import com.resume.cli.dto.ScoreResultDTO;
import com.resume.cli.service.HeuristicScoreService;
import com.resume.cli.service.ResumeExtractAgentService;
import com.resume.cli.service.ResumeScoreAgentService;
import com.resume.cli.service.TextCleanAgentService;
import com.resume.cli.util.FileUtil;
import com.resume.cli.util.JsonSchemaUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Mock 模式端到端：清洗 → 抽取 → 混合打分。
 */
@SpringBootTest(args = {"--help"})
@TestPropertySource(properties = {
        "resume.mock.enabled=true",
        "resume.rag.enabled=false",
        "resume.ocr.enabled=false"
})
class MockPipelineIntegrationTest {

    @Autowired
    private TextCleanAgentService cleanAgentService;
    @Autowired
    private ResumeExtractAgentService extractAgentService;
    @Autowired
    private ResumeScoreAgentService scoreAgentService;
    @Autowired
    private HeuristicScoreService heuristicScoreService;
    @Autowired
    private FileUtil fileUtil;
    @Autowired
    private JsonSchemaUtil jsonSchemaUtil;

    @Test
    void mockExtractAndHybridScore_pipeline() throws Exception {
        String cleaned = cleanAgentService.clean("raw resume text", true);
        assertFalse(cleaned.isBlank());

        ResumeStructDTO resume = extractAgentService.extract(cleaned, true);
        assertEquals("张三", resume.getName());
        assertFalse(resume.getExperience().isEmpty());
        assertFalse(resume.getSkills().isEmpty());
        assertNotNull(resume.getProjects());

        Path jd = Path.of("examples/jd.txt");
        assertTrue(Files.exists(jd));
        String jdText = fileUtil.readText(jd.toString());

        var heuristic = heuristicScoreService.analyze(resume, jdText);
        assertTrue(heuristic.overallScore() > 0);
        assertFalse(heuristic.matchedSkills().isEmpty());

        ScoreResultDTO score = scoreAgentService.score(resume, jdText, true);
        assertNotNull(score.getOverallScore());
        assertTrue(score.getOverallScore() >= 0 && score.getOverallScore() <= 100);
        assertNotNull(score.getComment());
        assertFalse(score.getInterviewQuestions().isEmpty());
        assertNotNull(score.getHeuristicScore());
        assertFalse(score.getMatchedSkills().isEmpty());
        assertFalse(score.getEvidence().isEmpty());
        assertEquals("2.0", score.getSchemaVersion());

        String json = jsonSchemaUtil.toPrettyJson(score);
        assertTrue(json.contains("overall_score"));
        assertTrue(json.contains("matched_skills"));
        assertTrue(json.contains("evidence"));
    }
}
