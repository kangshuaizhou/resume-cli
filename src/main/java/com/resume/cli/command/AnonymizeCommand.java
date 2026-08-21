package com.resume.cli.command;

import com.resume.cli.config.MockAiConfig;
import com.resume.cli.dto.ResumeStructDTO;
import com.resume.cli.service.AnonymizeService;
import com.resume.cli.service.ResumePipelineService;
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
 * Anonymize resume export.
 */
@Component
@Command(
        name = "anonymize",
        aliases = {"脱敏", "去标识"},
        header = "Anonymize resume export / 简历去标识化导出",
        description = {
                "Export anonymized JSON: mask PII, alias companies/schools, keep skills.",
                "抽取后脱敏导出：姓名/电话/邮箱/公司/学校别名，保留技能信号。"
        },
        mixinStandardHelpOptions = false
)
public class AnonymizeCommand implements Callable<Integer> {

    @Mixin
    private GlobalOption globalOption;

    @Parameters(index = "0", paramLabel = "PDF",
            description = "Resume PDF path / 简历 PDF 路径")
    private String pdfPath;

    @Option(names = {"--keep-city", "--保留城市"},
            description = "Keep original city field / 保留原始城市字段")
    private boolean keepCity;

    private final ResumePipelineService pipelineService;
    private final AnonymizeService anonymizeService;
    private final FileUtil fileUtil;
    private final JsonSchemaUtil jsonSchemaUtil;
    private final LogUtil logUtil;
    private final MockAiConfig mockAiConfig;

    public AnonymizeCommand(ResumePipelineService pipelineService,
                            AnonymizeService anonymizeService,
                            FileUtil fileUtil,
                            JsonSchemaUtil jsonSchemaUtil,
                            LogUtil logUtil,
                            MockAiConfig mockAiConfig) {
        this.pipelineService = pipelineService;
        this.anonymizeService = anonymizeService;
        this.fileUtil = fileUtil;
        this.jsonSchemaUtil = jsonSchemaUtil;
        this.logUtil = logUtil;
        this.mockAiConfig = mockAiConfig;
    }

    @Override
    public Integer call() {
        boolean mock = globalOption.isMock() || mockAiConfig.isEnabled();
        logUtil.step("anonymize", "抽取并脱敏 " + pdfPath);
        ResumeStructDTO raw = pipelineService.extractFromPdf(pdfPath, mock);
        ResumeStructDTO anon = anonymizeService.anonymize(raw);
        if (keepCity) {
            anon.setCity(raw.getCity());
        }
        String json = jsonSchemaUtil.toPrettyJson(anon);
        if (globalOption.getOutput() != null && !globalOption.getOutput().isBlank()) {
            fileUtil.writeText(globalOption.getOutput(), json);
            System.out.println("Written / 已写入: " + globalOption.getOutput());
            System.out.println("Candidate ID / 候选人代号: " + anon.getName());
        } else {
            System.out.println(json);
        }
        return 0;
    }
}
