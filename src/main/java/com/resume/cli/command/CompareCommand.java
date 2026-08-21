package com.resume.cli.command;

import com.resume.cli.config.MockAiConfig;
import com.resume.cli.dto.CompareResultDTO;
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
 * Compare one resume against multiple JDs.
 */
@Component
@Command(
        name = "compare",
        aliases = {"对比", "雷达"},
        header = "Compare resume vs multiple JDs / 多 JD 雷达对比",
        description = {
                "Compare one resume with multiple JDs and generate a radar chart report.",
                "同一简历对比多个岗位，生成雷达图报告（JSON/HTML/Markdown）。"
        },
        mixinStandardHelpOptions = false
)
public class CompareCommand implements Callable<Integer> {

    @Mixin
    private GlobalOption globalOption;

    @Parameters(index = "0", paramLabel = "PDF",
            description = "Resume PDF path / 简历 PDF 路径")
    private String pdfPath;

    @Option(names = {"--jd", "--岗位"}, required = true, arity = "1..*",
            description = "One or more JD files / 一个或多个 JD 文件")
    private List<String> jdPaths;

    private final ResumePipelineService pipelineService;
    private final FileUtil fileUtil;
    private final JsonSchemaUtil jsonSchemaUtil;
    private final HtmlReportService htmlReportService;
    private final LogUtil logUtil;
    private final MockAiConfig mockAiConfig;

    public CompareCommand(ResumePipelineService pipelineService,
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
        ResumeStructDTO resume = pipelineService.extractFromPdf(pdfPath, mock);
        List<CompareResultDTO.JdScoreItem> items = new ArrayList<>();

        for (String jdPath : jdPaths) {
            logUtil.step("compare", "对标 JD " + Path.of(jdPath).getFileName());
            String jdText = fileUtil.readText(jdPath);
            ScoreResultDTO score = pipelineService.scoreResume(resume, jdText, mock);
            items.add(CompareResultDTO.JdScoreItem.builder()
                    .jdPath(jdPath)
                    .jdTitle(extractTitle(jdText, jdPath))
                    .score(score)
                    .build());
        }

        items.sort(Comparator.comparing((CompareResultDTO.JdScoreItem i) -> i.getScore().getOverallScore()).reversed());
        CompareResultDTO.JdScoreItem best = items.get(0);

        CompareResultDTO result = CompareResultDTO.builder()
                .schemaVersion("2.0")
                .resumePath(pdfPath)
                .candidateName(resume.getName())
                .items(items)
                .recommendedJd(best.getJdTitle())
                .recommendedScore(best.getScore().getOverallScore())
                .build();

        System.out.printf("Recommended / 推荐岗位: %s (score / 总分 %d)%n",
                result.getRecommendedJd(), result.getRecommendedScore());
        for (CompareResultDTO.JdScoreItem item : items) {
            ScoreResultDTO s = item.getScore();
            System.out.printf("  - %-20s overall=%3d skill=%3d exp=%3d edu=%3d%n",
                    truncate(item.getJdTitle(), 20),
                    s.getOverallScore(), s.getSkillScore(), s.getExperienceScore(), s.getEducationScore());
        }

        String format = OutputSupport.resolveFormat(globalOption.getFormat(), globalOption.getOutput());
        String out = OutputSupport.renderCompare(format, jsonSchemaUtil, htmlReportService, result);
        if (globalOption.getOutput() != null && !globalOption.getOutput().isBlank()) {
            fileUtil.writeText(globalOption.getOutput(), out);
            System.out.println("Written / 已写入: " + globalOption.getOutput());
        } else {
            System.out.println(out);
        }
        return 0;
    }

    private static String extractTitle(String jdText, String path) {
        if (jdText != null) {
            for (String line : jdText.split("\\R")) {
                String t = line.trim();
                if (t.startsWith("岗位") || t.startsWith("职位") || t.toLowerCase().startsWith("title")) {
                    String title = t.replaceFirst("^岗位[:：]?", "")
                            .replaceFirst("^职位[:：]?", "")
                            .replaceFirst("(?i)^title[:：]?", "")
                            .trim();
                    if (!title.isBlank()) {
                        return title;
                    }
                }
            }
        }
        return Path.of(path).getFileName().toString();
    }

    private static String truncate(String s, int n) {
        if (s == null) return "";
        return s.length() <= n ? s : s.substring(0, n - 1) + "...";
    }
}
