package com.resume.cli.command;

import com.resume.cli.config.MockAiConfig;
import com.resume.cli.dto.RankResultDTO;
import com.resume.cli.dto.ResumeStructDTO;
import com.resume.cli.dto.ScoreResultDTO;
import com.resume.cli.service.HtmlReportService;
import com.resume.cli.service.ResumePipelineService;
import com.resume.cli.util.FileUtil;
import com.resume.cli.util.JsonSchemaUtil;
import com.resume.cli.util.LogUtil;
import com.resume.cli.util.OutputSupport;
import org.springframework.stereotype.Component;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * Rank multiple resumes against one JD.
 */
@Component
@Command(
        name = "rank",
        aliases = {"排名", "批量"},
        header = "Rank resumes against one JD / 批量简历排名",
        description = {
                "Score and rank resumes in a folder against one JD; JSON/HTML/Markdown output.",
                "对文件夹内多份 PDF 相对同一 JD 打分并排序；支持 JSON/HTML/Markdown。"
        },
        mixinStandardHelpOptions = false
)
public class RankCommand implements Callable<Integer> {

    @Mixin
    private GlobalOption globalOption;

    @Parameters(index = "0", paramLabel = "PATH",
            description = "Resume PDF or folder / 简历 PDF 或文件夹")
    private String path;

    @Option(names = {"--jd", "--岗位"}, required = true,
            description = "Job description file / 岗位 JD 文本文件")
    private String jdPath;

    private final ResumePipelineService pipelineService;
    private final FileUtil fileUtil;
    private final JsonSchemaUtil jsonSchemaUtil;
    private final HtmlReportService htmlReportService;
    private final LogUtil logUtil;
    private final MockAiConfig mockAiConfig;

    public RankCommand(ResumePipelineService pipelineService,
                       FileUtil fileUtil,
                       JsonSchemaUtil jsonSchemaUtil,
                       HtmlReportService htmlReportService,
                       LogUtil logUtil,
                       MockAiConfig mockAiConfig) {
        this.pipelineService = pipelineService;
        this.fileUtil = fileUtil;
        this.jsonSchemaUtil = jsonSchemaUtil;
        this.htmlReportService = htmlReportService;
        this.logUtil = logUtil;
        this.mockAiConfig = mockAiConfig;
    }

    @Override
    public Integer call() {
        boolean mock = globalOption.isMock() || mockAiConfig.isEnabled();
        String jdText = fileUtil.readText(jdPath);
        List<Path> targets = fileUtil.resolvePdfTargets(path);
        List<RankResultDTO.RankItem> items = new ArrayList<>();

        for (Path pdf : targets) {
            logUtil.step("rank", "处理 " + pdf.getFileName());
            ResumeStructDTO resume = pipelineService.extractFromPdf(pdf.toString(), mock);
            ScoreResultDTO score = pipelineService.scoreResume(resume, jdText, mock);
            items.add(RankResultDTO.RankItem.builder()
                    .name(resume.getName())
                    .pdfPath(pdf.toString())
                    .score(score)
                    .build());
        }

        items.sort(Comparator.comparing((RankResultDTO.RankItem i) -> i.getScore().getOverallScore()).reversed());
        for (int i = 0; i < items.size(); i++) {
            items.get(i).setRank(i + 1);
        }

        RankResultDTO result = RankResultDTO.builder()
                .schemaVersion("2.0")
                .jdPath(jdPath)
                .candidateCount(items.size())
                .rankings(items)
                .build();

        OutputSupport.printTerminalRank(result);

        String format = OutputSupport.resolveFormat(globalOption.getFormat(), globalOption.getOutput());
        String out = OutputSupport.renderRank(format, jsonSchemaUtil, htmlReportService, result);
        if (globalOption.getOutput() != null && !globalOption.getOutput().isBlank()) {
            fileUtil.writeText(globalOption.getOutput(), out);
            System.out.println("Written / 已写入: " + globalOption.getOutput());
        } else {
            System.out.println(out);
        }
        return 0;
    }
}
