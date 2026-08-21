package com.resume.cli.command;

import com.resume.cli.config.MockAiConfig;
import com.resume.cli.service.PdfParseService;
import com.resume.cli.util.FileUtil;
import com.resume.cli.util.LogUtil;
import org.springframework.stereotype.Component;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Parameters;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * Parse PDF resume text.
 */
@Component
@Command(
        name = "parse",
        aliases = {"解析"},
        header = "Parse PDF resume text / 解析 PDF 简历文本",
        description = {
                "Extract text from a local PDF (OCR/vision fallback); supports folder batch.",
                "读取本地 PDF 并提取文本；扫描件可 OCR/多模态；支持文件夹批量。"
        },
        mixinStandardHelpOptions = false
)
public class ParseCommand implements Callable<Integer> {

    @Mixin
    private GlobalOption globalOption;

    @Parameters(index = "0", paramLabel = "PATH",
            description = "PDF file or folder / PDF 文件或文件夹")
    private String path;

    private final PdfParseService pdfParseService;
    private final FileUtil fileUtil;
    private final LogUtil logUtil;
    private final MockAiConfig mockAiConfig;

    public ParseCommand(PdfParseService pdfParseService, FileUtil fileUtil, LogUtil logUtil, MockAiConfig mockAiConfig) {
        this.pdfParseService = pdfParseService;
        this.fileUtil = fileUtil;
        this.logUtil = logUtil;
        this.mockAiConfig = mockAiConfig;
    }

    @Override
    public Integer call() {
        boolean mock = globalOption.isMock() || mockAiConfig.isEnabled();
        List<Path> targets = fileUtil.resolvePdfTargets(path);
        StringBuilder all = new StringBuilder();
        for (Path pdf : targets) {
            logUtil.step("parse", "处理 " + pdf.getFileName());
            String text;
            if (mock) {
                text = """
                        【Mock 解析结果】
                        姓名：张三
                        电话：13800000000
                        邮箱：zhangsan@example.com
                        城市：杭州
                        教育：浙江大学 · 计算机科学与技术 · 本科 · 2020
                        经历：示例科技 · 后端工程师 · 2021-至今 · Spring Boot 与大模型 API
                        技能：Java, Spring Boot, MySQL, Redis, Docker
                        """.trim();
                logUtil.step("parse", "Mock 模式输出样例文本");
            } else {
                text = pdfParseService.parse(pdf.toString());
            }
            if (targets.size() > 1) {
                all.append("===== ").append(pdf.getFileName()).append(" =====\n");
            }
            all.append(text).append("\n\n");
        }
        String result = all.toString().trim();
        if (globalOption.getOutput() != null && !globalOption.getOutput().isBlank()) {
            fileUtil.writeText(globalOption.getOutput(), result);
            System.out.println("Written / 已写入: " + globalOption.getOutput());
        } else {
            System.out.println(result);
        }
        return 0;
    }
}
