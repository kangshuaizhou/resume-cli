package com.resume.cli.command;

import org.springframework.stereotype.Component;
import picocli.CommandLine.Command;

/**
 * 根命令：resume-cli
 */
@Component
@Command(
        name = "resume-cli",
        description = "AI 简历解析工具：parse / extract / score / rank / compare / anonymize / stats",
        mixinStandardHelpOptions = true,
        version = "resume-cli 2.1.0",
        subcommands = {
                ParseCommand.class,
                ExtractCommand.class,
                ScoreCommand.class,
                RankCommand.class,
                CompareCommand.class,
                AnonymizeCommand.class,
                StatsCommand.class
        }
)
public class ResumeCliRootCommand implements Runnable {

    @Override
    public void run() {
        System.out.println("请指定子命令: parse | extract | score | rank | compare | anonymize | stats，使用 --help 查看帮助。");
    }
}
