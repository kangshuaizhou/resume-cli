package com.resume.cli;

import com.resume.cli.command.ResumeCliRootCommand;
import com.resume.cli.exception.GlobalExceptionHandler;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import picocli.CommandLine;
import picocli.CommandLine.IFactory;

/**
 * Spring Boot + Picocli 启动入口。
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class ResumeCliApplication implements CommandLineRunner, ExitCodeGenerator {

    private final IFactory factory;
    private final ResumeCliRootCommand rootCommand;
    private final GlobalExceptionHandler exceptionHandler;
    private int exitCode;

    public ResumeCliApplication(IFactory factory,
                                ResumeCliRootCommand rootCommand,
                                GlobalExceptionHandler exceptionHandler) {
        this.factory = factory;
        this.rootCommand = rootCommand;
        this.exceptionHandler = exceptionHandler;
    }

    public static void main(String[] args) {
        // Windows 终端 UTF-8，避免中文乱码
        System.setProperty("file.encoding", "UTF-8");
        System.setProperty("stdout.encoding", "UTF-8");
        System.setProperty("stderr.encoding", "UTF-8");
        try {
            // 启用 Windows 控制台 ANSI 彩色（评分看板 / 演示效果）
            org.fusesource.jansi.AnsiConsole.systemInstall();
        } catch (Throwable ignored) {
            // ignore
        }
        try {
            System.setOut(new java.io.PrintStream(System.out, true, java.nio.charset.StandardCharsets.UTF_8));
            System.setErr(new java.io.PrintStream(System.err, true, java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception ignored) {
            // ignore
        }
        // 不把 Picocli 参数（--mock/--output）当作 Spring 配置属性解析
        SpringApplication app = new SpringApplication(ResumeCliApplication.class);
        app.setAddCommandLineProperties(false);
        System.exit(SpringApplication.exit(app.run(args)));
    }

    @Override
    public void run(String... args) {
        // 桌面模式：只启动 Spring 容器，不执行 Picocli
        if ("desktop".equalsIgnoreCase(System.getProperty("resume.ui"))) {
            return;
        }
        try {
            exitCode = new CommandLine(rootCommand, factory)
                    .setExecutionExceptionHandler((ex, commandLine, parseResult) ->
                            exceptionHandler.handle(ex))
                    .setParameterExceptionHandler((ex, args1) -> {
                        System.err.println("[错误] [PARAM] " + ex.getMessage());
                        commandLineUsage(ex.getCommandLine());
                        return 2;
                    })
                    .execute(args);
        } catch (Exception e) {
            exitCode = exceptionHandler.handle(e);
        }
    }

    private void commandLineUsage(CommandLine cmd) {
        if (cmd != null) {
            cmd.usage(System.err);
        }
    }

    @Override
    public int getExitCode() {
        return exitCode;
    }
}
