package com.resume.cli.command;

import picocli.CommandLine;

/**
 * 全局参数 mixin：--mock / --output（由各子命令 @Mixin 引入）。
 */
public class GlobalOption {

    @CommandLine.Option(
            names = {"--mock", "--模拟"},
            description = "离线 Mock 模式：不调用 AI API，使用本地预置样例数据"
    )
    private boolean mock;

    @CommandLine.Option(
            names = {"--output", "-o", "--输出"},
            description = "将结果输出到指定文件（文本或 JSON）"
    )
    private String output;

    public boolean isMock() {
        return mock;
    }

    public String getOutput() {
        return output;
    }
}
