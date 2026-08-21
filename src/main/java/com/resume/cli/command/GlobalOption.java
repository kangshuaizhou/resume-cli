package com.resume.cli.command;

import picocli.CommandLine;

/**
 * Global options mixin (bilingual).
 */
public class GlobalOption {

    @CommandLine.Option(
            names = {"--mock", "--模拟"},
            description = "Offline mock mode (no AI API) / 离线演示模式（不调用 AI）"
    )
    private boolean mock;

    @CommandLine.Option(
            names = {"--output", "-o", "--输出"},
            description = "Write result to file / 将结果写入文件"
    )
    private String output;

    @CommandLine.Option(
            names = {"--format", "-f", "--格式"},
            description = "Output format / 输出格式: json | html | md"
    )
    private String format;

    @CommandLine.Option(
            names = {"-h", "--help", "--帮助"},
            usageHelp = true,
            description = "Show help / 显示帮助信息"
    )
    private boolean helpRequested;

    public boolean isMock() {
        return mock;
    }

    public String getOutput() {
        return output;
    }

    public String getFormat() {
        return format;
    }
}
