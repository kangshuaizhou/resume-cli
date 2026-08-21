package com.resume.cli.command;

import com.resume.cli.config.MockAiConfig;
import com.resume.cli.dto.ResumeStructDTO;
import com.resume.cli.dto.ScoreResultDTO;
import com.resume.cli.service.PdfParseService;
import com.resume.cli.service.ResumeExtractAgentService;
import com.resume.cli.service.ResumeScoreAgentService;
import com.resume.cli.service.TextCleanAgentService;
import com.resume.cli.util.FileUtil;
import com.resume.cli.util.JsonSchemaUtil;
import com.resume.cli.util.LogUtil;
import org.springframework.stereotype.Component;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.util.concurrent.Callable;

/**
 * JD 匹配评分命令。
 */
@Component
@Command(
        name = "score",
        aliases = {"打分", "评分"},
        description = "根据 JD 对简历进行 AI 匹配评分（解析→清洗→抽取→打分）",
        mixinStandardHelpOptions = true
)
public class ScoreCommand implements Callable<Integer> {

    @Mixin
    private GlobalOption globalOption;

    @Parameters(index = "0", paramLabel = "PDF", description = "简历 PDF 路径")
    private String pdfPath;

    @Option(names = {"--jd", "--岗位"}, required = true, description = "岗位 JD 文本文件路径")
    private String jdPath;

    private final PdfParseService pdfParseService;
    private final TextCleanAgentService cleanAgentService;
    private final ResumeExtractAgentService extractAgentService;
    private final ResumeScoreAgentService scoreAgentService;
    private final FileUtil fileUtil;
    private final JsonSchemaUtil jsonSchemaUtil;
    private final LogUtil logUtil;
    private final MockAiConfig mockAiConfig;

    public ScoreCommand(PdfParseService pdfParseService,
                        TextCleanAgentService cleanAgentService,
                        ResumeExtractAgentService extractAgentService,
                        ResumeScoreAgentService scoreAgentService,
                        FileUtil fileUtil,
                        JsonSchemaUtil jsonSchemaUtil,
                        LogUtil logUtil,
                        MockAiConfig mockAiConfig) {
        this.pdfParseService = pdfParseService;
        this.cleanAgentService = cleanAgentService;
        this.extractAgentService = extractAgentService;
        this.scoreAgentService = scoreAgentService;
        this.fileUtil = fileUtil;
        this.jsonSchemaUtil = jsonSchemaUtil;
        this.logUtil = logUtil;
        this.mockAiConfig = mockAiConfig;
    }

    @Override
    public Integer call() {
        boolean mock = globalOption.isMock() || mockAiConfig.isEnabled();
        String jdText = fileUtil.readText(jdPath);

        logUtil.step("score", "开始 JD 匹配评分链路");
        String raw = mock ? "mock-raw-resume" : pdfParseService.parse(pdfPath);
        String cleaned = cleanAgentService.clean(raw, mock);
        ResumeStructDTO resume = extractAgentService.extract(cleaned, mock);
        ScoreResultDTO score = scoreAgentService.score(resume, jdText, mock);

        String json = jsonSchemaUtil.toPrettyJson(score);
        if (globalOption.getOutput() != null && !globalOption.getOutput().isBlank()) {
            fileUtil.writeText(globalOption.getOutput(), json);
            System.out.println("已写入: " + globalOption.getOutput());
        } else {
            System.out.println(json);
        }
        return 0;
    }
}
