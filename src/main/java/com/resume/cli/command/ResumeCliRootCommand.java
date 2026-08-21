package com.resume.cli.command;

import org.springframework.stereotype.Component;
import picocli.CommandLine.Command;

/**
 * 根命令：resume-cli
 */
@Component
@Command(
        name = "resume-cli",
        description = "AI 简历解析工具：解析(parse) / 抽取(extract) / 打分(score)",
        mixinStandardHelpOptions = true,
        version = "resume-cli 1.0.0",
        subcommands = {
                ParseCommand.class,
                ExtractCommand.class,
                ScoreCommand.class
        }
)
public class ResumeCliRootCommand implements Runnable {

    @Override
    public void run() {
        System.out.println("请指定子命令: 解析(parse) | 抽取(extract) | 打分(score)，使用 --help 查看帮助。");
    }
}
