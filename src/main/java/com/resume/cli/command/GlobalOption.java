package com.resume.cli.command;

import picocli.CommandLine;

/**
 * 全局参数 mixin：--mock / --output / --format。
 */
public class GlobalOption {

    @CommandLine.Option(
            names = {"--mock", "--模拟"},
            description = "离线 Mock 模式：不调用 AI API，使用本地预置样例数据"
    )
    private boolean mock;

    @CommandLine.Option(
            names = {"--output", "-o", "--输出"},
            description = "将结果输出到指定文件（文本/JSON/HTML/Markdown）"
    )
    private String output;

    @CommandLine.Option(
            names = {"--format", "-f", "--格式"},
            description = "输出格式: json（默认）| html | md；也可由输出文件后缀推断"
    )
    private String format;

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
