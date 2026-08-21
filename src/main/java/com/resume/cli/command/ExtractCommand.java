package com.resume.cli.command;

import com.resume.cli.config.MockAiConfig;
import com.resume.cli.dto.ResumeStructDTO;
import com.resume.cli.service.ResumePipelineService;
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
 * Extract structured resume JSON.
 */
@Component
@Command(
        name = "extract",
        aliases = {"抽取"},
        header = "Extract structured resume JSON / 结构化抽取简历信息",
        description = {
                "Clean text then extract name/phone/education/experience/skills with JSON validation.",
                "清洗后抽取姓名/电话/教育/经历/项目/技能等字段，并做 JSON 校验。"
        },
        mixinStandardHelpOptions = false
)
public class ExtractCommand implements Callable<Integer> {

    @Mixin
    private GlobalOption globalOption;

    @Parameters(index = "0", paramLabel = "PATH",
            description = "PDF file or folder / PDF 文件或文件夹")
    private String path;

    private final ResumePipelineService pipelineService;
    private final FileUtil fileUtil;
    private final JsonSchemaUtil jsonSchemaUtil;
    private final LogUtil logUtil;
    private final MockAiConfig mockAiConfig;

    public ExtractCommand(ResumePipelineService pipelineService,
                          FileUtil fileUtil,
                          JsonSchemaUtil jsonSchemaUtil,
                          LogUtil logUtil,
                          MockAiConfig mockAiConfig) {
        this.pipelineService = pipelineService;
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
            results.add(pipelineService.extractFromPdf(pdf.toString(), mock));
        }

        String json = results.size() == 1
                ? jsonSchemaUtil.toPrettyJson(results.get(0))
                : jsonSchemaUtil.toPrettyJson(results);

        if (globalOption.getOutput() != null && !globalOption.getOutput().isBlank()) {
            fileUtil.writeText(globalOption.getOutput(), json);
            System.out.println("Written / 已写入: " + globalOption.getOutput());
        } else {
            System.out.println(json);
        }
        return 0;
    }
}
