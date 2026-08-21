package com.resume.cli.command;

import com.resume.cli.service.MetricsService;
import org.springframework.stereotype.Component;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import java.util.concurrent.Callable;

/**
 * Local run metrics.
 */
@Component
@Command(
        name = "stats",
        aliases = {"指标", "统计"},
        header = "Local run metrics / 本地运行指标",
        description = {
                "Show AI latency, tokens, score counts and cache hits.",
                "查看 AI 调用耗时、token、打分次数与缓存命中。"
        },
        mixinStandardHelpOptions = false
)
public class StatsCommand implements Callable<Integer> {

    @Option(names = {"-h", "--help", "--帮助"}, usageHelp = true,
            description = "Show help / 显示帮助信息")
    private boolean helpRequested;

    private final MetricsService metricsService;

    public StatsCommand(MetricsService metricsService) {
        this.metricsService = metricsService;
    }

    @Override
    public Integer call() {
        System.out.println(metricsService.summarize());
        return 0;
    }
}
