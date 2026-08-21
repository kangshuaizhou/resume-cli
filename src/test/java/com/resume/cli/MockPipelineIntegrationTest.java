package com.resume.cli;

import com.resume.cli.dto.ResumeStructDTO;
import com.resume.cli.dto.ScoreResultDTO;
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
 * Mock 模式端到端：清洗 → 抽取 → 打分，不调用外部 AI。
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
    private FileUtil fileUtil;
    @Autowired
    private JsonSchemaUtil jsonSchemaUtil;

    @Test
    void mockExtractAndScore_pipeline() throws Exception {
        String cleaned = cleanAgentService.clean("raw resume text", true);
        assertFalse(cleaned.isBlank());

        ResumeStructDTO resume = extractAgentService.extract(cleaned, true);
        assertEquals("张三", resume.getName());
        assertFalse(resume.getExperience().isEmpty());
        assertFalse(resume.getSkills().isEmpty());

        Path jd = Path.of("examples/jd.txt");
        assertTrue(Files.exists(jd));
        ScoreResultDTO score = scoreAgentService.score(resume, fileUtil.readText(jd.toString()), true);
        assertNotNull(score.getOverallScore());
        assertTrue(score.getOverallScore() >= 0 && score.getOverallScore() <= 100);
        assertNotNull(score.getComment());
        assertFalse(score.getInterviewQuestions().isEmpty());

        String json = jsonSchemaUtil.toPrettyJson(score);
        assertTrue(json.contains("overall_score"));
        assertTrue(json.contains("interview_questions"));
    }
}
