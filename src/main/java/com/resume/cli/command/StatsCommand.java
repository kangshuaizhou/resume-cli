package com.resume.cli.command;

import com.resume.cli.service.MetricsService;
import org.springframework.stereotype.Component;
import picocli.CommandLine.Command;

import java.util.concurrent.Callable;

/**
 * 本地运行指标汇总。
 */
@Component
@Command(
        name = "stats",
        aliases = {"指标", "统计"},
        description = "查看本地 AI/打分运行指标（耗时、token、缓存命中）",
        mixinStandardHelpOptions = true
)
public class StatsCommand implements Callable<Integer> {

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
