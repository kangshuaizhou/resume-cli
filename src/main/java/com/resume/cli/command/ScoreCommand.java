package com.resume.cli.command;

import com.resume.cli.config.MockAiConfig;
import com.resume.cli.dto.ResumeStructDTO;
import com.resume.cli.dto.ScoreResultDTO;
import com.resume.cli.service.HtmlReportService;
import com.resume.cli.service.ResumePipelineService;
import com.resume.cli.util.FileUtil;
import com.resume.cli.util.JsonSchemaUtil;
import com.resume.cli.util.OutputSupport;
import org.springframework.stereotype.Component;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.util.concurrent.Callable;

/**
 * Score resume against JD.
 */
@Component
@Command(
        name = "score",
        aliases = {"打分", "评分"},
        header = "Score resume against JD / JD 匹配评分",
        description = {
                "Hybrid heuristic + AI scoring with scores, comments, interview questions and evidence.",
                "混合启发式 + AI 打分，输出分数、评语、面试题与证据链；支持 JSON/HTML/Markdown。"
        },
        mixinStandardHelpOptions = false
)
public class ScoreCommand implements Callable<Integer> {

    @Mixin
    private GlobalOption globalOption;

    @Parameters(index = "0", paramLabel = "PDF",
            description = "Resume PDF path / 简历 PDF 路径")
    private String pdfPath;

    @Option(names = {"--jd", "--岗位"}, required = true,
            description = "Job description file / 岗位 JD 文本文件")
    private String jdPath;

    private final ResumePipelineService pipelineService;
    private final FileUtil fileUtil;
    private final JsonSchemaUtil jsonSchemaUtil;
    private final HtmlReportService htmlReportService;
    private final MockAiConfig mockAiConfig;

    public ScoreCommand(ResumePipelineService pipelineService,
                        FileUtil fileUtil,
                        JsonSchemaUtil jsonSchemaUtil,
                        HtmlReportService htmlReportService,
                        MockAiConfig mockAiConfig) {
        this.pipelineService = pipelineService;
        this.fileUtil = fileUtil;
        this.jsonSchemaUtil = jsonSchemaUtil;
        this.htmlReportService = htmlReportService;
        this.mockAiConfig = mockAiConfig;
    }

    @Override
    public Integer call() {
        boolean mock = globalOption.isMock() || mockAiConfig.isEnabled();
        String jdText = fileUtil.readText(jdPath);
        ResumeStructDTO resume = pipelineService.extractFromPdf(pdfPath, mock);
        ScoreResultDTO score = pipelineService.scoreResume(resume, jdText, mock);

        String format = OutputSupport.resolveFormat(globalOption.getFormat(), globalOption.getOutput());
        String out = OutputSupport.renderScore(format, jsonSchemaUtil, htmlReportService, pdfPath, jdPath, resume, score);
        // 终端看板优先展示，方便演示时一眼看到重点
        OutputSupport.printTerminalScore(resume, score);
        if (globalOption.getOutput() != null && !globalOption.getOutput().isBlank()) {
            fileUtil.writeText(globalOption.getOutput(), out);
            System.out.println("Written / 已写入: " + globalOption.getOutput());
        } else if (!"html".equals(format) && !"md".equals(format)) {
            // JSON 默认仍输出，便于管道；看板已在上方
            System.out.println(out);
        } else {
            System.out.println(out);
        }
        return 0;
    }
}
