package com.resume.cli.command;

import com.resume.cli.config.MockAiConfig;
import com.resume.cli.dto.ResumeStructDTO;
import com.resume.cli.service.PdfParseService;
import com.resume.cli.service.ResumeExtractAgentService;
import com.resume.cli.service.TextCleanAgentService;
import com.resume.cli.service.VectorRagCacheService;
import com.resume.cli.util.FileUtil;
import com.resume.cli.util.JsonSchemaUtil;
import com.resume.cli.util.LogUtil;
import org.springframework.stereotype.Component;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Parameters;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * AI 结构化信息抽取命令。
 */
@Component
@Command(
        name = "extract",
        aliases = {"抽取"},
        description = "AI 结构化抽取简历信息（清洗 Agent → 抽取 Agent），支持文件夹批量",
        mixinStandardHelpOptions = true
)
public class ExtractCommand implements Callable<Integer> {

    @Mixin
    private GlobalOption globalOption;

    @Parameters(index = "0", paramLabel = "PATH", description = "PDF 文件路径或文件夹")
    private String path;

    private final PdfParseService pdfParseService;
    private final TextCleanAgentService cleanAgentService;
    private final ResumeExtractAgentService extractAgentService;
    private final VectorRagCacheService ragCacheService;
    private final FileUtil fileUtil;
    private final JsonSchemaUtil jsonSchemaUtil;
    private final LogUtil logUtil;
    private final MockAiConfig mockAiConfig;

    public ExtractCommand(PdfParseService pdfParseService,
                          TextCleanAgentService cleanAgentService,
                          ResumeExtractAgentService extractAgentService,
                          VectorRagCacheService ragCacheService,
                          FileUtil fileUtil,
                          JsonSchemaUtil jsonSchemaUtil,
                          LogUtil logUtil,
                          MockAiConfig mockAiConfig) {
        this.pdfParseService = pdfParseService;
        this.cleanAgentService = cleanAgentService;
        this.extractAgentService = extractAgentService;
        this.ragCacheService = ragCacheService;
        this.fileUtil = fileUtil;
        this.jsonSchemaUtil = jsonSchemaUtil;
        this.logUtil = logUtil;
        this.mockAiConfig = mockAiConfig;
    }

    @Override
    public Integer call() {
        boolean mock = globalOption.isMock() || mockAiConfig.isEnabled();
        List<Path> targets = fileUtil.resolvePdfTargets(path);
        List<ResumeStructDTO> results = new ArrayList<>();

        for (Path pdf : targets) {
            logUtil.step("extract", "链式处理 " + pdf.getFileName());
            String raw = mock ? "mock-raw-resume" : pdfParseService.parse(pdf.toString());
            String cleaned = cleanAgentService.clean(raw, mock);
            ResumeStructDTO dto = extractAgentService.extract(cleaned, mock);
            ragCacheService.putResume(dto);
            results.add(dto);
        }

        String json = results.size() == 1
                ? jsonSchemaUtil.toPrettyJson(results.get(0))
                : jsonSchemaUtil.toPrettyJson(results);

        if (globalOption.getOutput() != null && !globalOption.getOutput().isBlank()) {
            fileUtil.writeText(globalOption.getOutput(), json);
            System.out.println("已写入: " + globalOption.getOutput());
        } else {
            System.out.println(json);
        }
        return 0;
    }
}
