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
 * 简历文本解析命令：支持单文件与文件夹批量解析。
 */
@Component
@Command(
        name = "parse",
        aliases = {"解析"},
        description = "解析 PDF 简历文本（支持扫描件 OCR / 多模态识别，支持文件夹批量）",
        mixinStandardHelpOptions = true
)
public class ParseCommand implements Callable<Integer> {

    @Mixin
    private GlobalOption globalOption;

    @Parameters(index = "0", paramLabel = "PATH", description = "PDF 文件路径或包含 PDF 的文件夹")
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
            System.out.println("已写入: " + globalOption.getOutput());
        } else {
            System.out.println(result);
        }
        return 0;
    }
}
