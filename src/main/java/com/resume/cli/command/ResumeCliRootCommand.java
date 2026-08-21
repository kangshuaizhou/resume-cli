package com.resume.cli.command;

import org.springframework.stereotype.Component;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

/**
 * Root command with bilingual help.
 */
@Component
@Command(
        name = "resume-cli",
        header = {
                "resume-cli - AI Resume Parsing CLI",
                "AI 简历解析命令行工具"
        },
        description = {
                "Parse PDF resumes, extract structured JSON, and score against a job description.",
                "从 PDF 简历提取文本、结构化信息，并按 JD 做匹配评分。"
        },
        footer = {
                "",
                "Examples / 示例:",
                "  resume-cli parse ./resume.pdf",
                "  resume-cli extract ./resume.pdf --mock",
                "  resume-cli score ./resume.pdf --jd ./jd.txt --mock",
                "  resume-cli 解析 ./resume.pdf --模拟",
                "",
                "Use: resume-cli <command> --help   或   resume-cli <命令> --帮助"
        },
        version = {
                "resume-cli 2.1.0",
                "Java 17 + Spring Boot + Picocli"
        },
        mixinStandardHelpOptions = false,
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

    @Option(names = {"-h", "--help", "--帮助"}, usageHelp = true,
            description = "Show help / 显示帮助信息")
    private boolean helpRequested;

    @Option(names = {"-V", "--version", "--版本"}, versionHelp = true,
            description = "Show version / 显示版本信息")
    private boolean versionRequested;

    @Override
    public void run() {
        System.out.println("Please specify a subcommand / 请指定子命令:");
        System.out.println("  parse(解析) | extract(抽取) | score(打分) | rank(排名) | compare(对比) | anonymize(脱敏) | stats(指标)");
        System.out.println("Use --help or --帮助 for details.");
    }
}
