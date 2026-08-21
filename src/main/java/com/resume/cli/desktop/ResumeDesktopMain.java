package com.resume.cli.desktop;

import com.resume.cli.ResumeCliApplication;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.context.ConfigurableApplicationContext;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.nio.charset.StandardCharsets;

/**
 * Desktop entry: reuse the same Spring services as the CLI.
 * <p>
 * Run:
 * <pre>
 *   mvn -q exec:java -Dexec.mainClass=com.resume.cli.desktop.ResumeDesktopMain
 *   java -Dloader.main=com.resume.cli.desktop.ResumeDesktopMain -jar target/resume-cli.jar
 * </pre>
 */
public final class ResumeDesktopMain {

    private ResumeDesktopMain() {
    }

    public static void main(String[] args) {
        System.setProperty("resume.ui", "desktop");
        System.setProperty("file.encoding", "UTF-8");
        System.setProperty("stdout.encoding", "UTF-8");
        System.setProperty("stderr.encoding", "UTF-8");
        try {
            System.setOut(new java.io.PrintStream(System.out, true, StandardCharsets.UTF_8));
            System.setErr(new java.io.PrintStream(System.err, true, StandardCharsets.UTF_8));
        } catch (Exception ignored) {
            // ignore
        }

        SpringApplication app = new SpringApplication(ResumeCliApplication.class);
        app.setWebApplicationType(WebApplicationType.NONE);
        app.setAddCommandLineProperties(false);
        app.setLogStartupInfo(false);
        ConfigurableApplicationContext ctx = app.run(args);

        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // keep default
            }
            ResumeDesktopFrame frame = new ResumeDesktopFrame(ctx);
            frame.setVisible(true);
        });
    }
}
