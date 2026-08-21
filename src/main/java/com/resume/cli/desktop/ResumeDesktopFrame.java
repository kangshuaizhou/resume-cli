package com.resume.cli.desktop;

import com.resume.cli.config.MockAiConfig;
import com.resume.cli.dto.CompareResultDTO;
import com.resume.cli.dto.ResumeStructDTO;
import com.resume.cli.dto.ScoreResultDTO;
import com.resume.cli.service.HtmlReportService;
import com.resume.cli.service.PdfParseService;
import com.resume.cli.service.ResumePipelineService;
import com.resume.cli.util.FileUtil;
import com.resume.cli.util.JsonSchemaUtil;
import org.springframework.context.ConfigurableApplicationContext;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thin Swing shell over resume-cli services (parse / extract / score / compare).
 */
public class ResumeDesktopFrame extends JFrame {

    private final ConfigurableApplicationContext ctx;
    private final JTextField pdfField = new JTextField();
    private final JTextField jdField = new JTextField();
    private final JTextField jd2Field = new JTextField();
    private final JCheckBox mockBox = new JCheckBox("Mock 离线演示 / Offline mock", true);
    private final JTextArea output = new JTextArea();
    private final JLabel status = new JLabel("Ready / 就绪");
    private final JProgressBar progress = new JProgressBar();
    private final AtomicReference<Path> lastHtml = new AtomicReference<>();

    public ResumeDesktopFrame(ConfigurableApplicationContext ctx) {
        super("resume-cli Desktop · AI 简历解析");
        this.ctx = ctx;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(960, 680));
        setLocationRelativeTo(null);
        buildUi();
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                ctx.close();
            }
        });
    }

    private void buildUi() {
        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        root.setBackground(new Color(0xF6, 0xF1, 0xE8));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JLabel title = new JLabel("resume-cli Desktop");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        JLabel sub = new JLabel("CLI 同款能力 · 桌面可视化 / Same engine as CLI");
        sub.setForeground(new Color(0x57, 0x53, 0x4E));
        header.add(title, BorderLayout.NORTH);
        header.add(sub, BorderLayout.SOUTH);
        root.add(header, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 4, 6, 4);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.gridy = 0;
        addFileRow(form, c, 0, "简历 PDF / Resume", pdfField, "pdf");
        addFileRow(form, c, 1, "岗位 JD / Job Desc", jdField, "txt");
        addFileRow(form, c, 2, "对比 JD2（可选）/ JD2", jd2Field, "txt");

        c.gridx = 0;
        c.gridy = 3;
        c.gridwidth = 3;
        form.add(mockBox, c);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);
        JButton parseBtn = actionButton("解析 Parse", this::doParse);
        JButton extractBtn = actionButton("抽取 Extract", this::doExtract);
        JButton scoreBtn = actionButton("评分 Score", this::doScore);
        JButton compareBtn = actionButton("对比 Compare", this::doCompare);
        JButton openHtmlBtn = actionButton("打开报告 Open HTML", this::openLastHtml);
        actions.add(parseBtn);
        actions.add(extractBtn);
        actions.add(scoreBtn);
        actions.add(compareBtn);
        actions.add(openHtmlBtn);

        c.gridy = 4;
        form.add(actions, c);
        root.add(form, BorderLayout.CENTER);

        output.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        output.setLineWrap(true);
        output.setWrapStyleWord(true);
        output.setEditable(false);
        JScrollPane scroll = new JScrollPane(output);
        scroll.setPreferredSize(new Dimension(900, 360));
        scroll.setBorder(BorderFactory.createTitledBorder("输出 / Output"));

        JPanel south = new JPanel(new BorderLayout(8, 8));
        south.setOpaque(false);
        progress.setIndeterminate(false);
        progress.setStringPainted(true);
        progress.setString("");
        south.add(scroll, BorderLayout.CENTER);
        JPanel statusRow = new JPanel(new BorderLayout(8, 0));
        statusRow.setOpaque(false);
        statusRow.add(status, BorderLayout.CENTER);
        statusRow.add(progress, BorderLayout.EAST);
        progress.setPreferredSize(new Dimension(180, 18));
        south.add(statusRow, BorderLayout.SOUTH);
        root.add(south, BorderLayout.SOUTH);

        setContentPane(root);
        pack();
    }

    private void addFileRow(JPanel form, GridBagConstraints c, int row, String label, JTextField field, String ext) {
        c.gridy = row;
        c.gridx = 0;
        c.weightx = 0;
        c.gridwidth = 1;
        form.add(new JLabel(label), c);
        c.gridx = 1;
        c.weightx = 1;
        field.setColumns(42);
        form.add(field, c);
        c.gridx = 2;
        c.weightx = 0;
        JButton browse = new JButton("浏览...");
        browse.addActionListener(e -> chooseFile(field, ext));
        form.add(browse, c);
    }

    private JButton actionButton(String text, Runnable action) {
        JButton btn = new JButton(text);
        btn.addActionListener(e -> action.run());
        return btn;
    }

    private void chooseFile(JTextField target, String ext) {
        JFileChooser chooser = new JFileChooser(new File("examples").getAbsoluteFile());
        if ("pdf".equals(ext)) {
            chooser.setFileFilter(new FileNameExtensionFilter("PDF", "pdf"));
        } else {
            chooser.setFileFilter(new FileNameExtensionFilter("Text", "txt", "md", "jd"));
        }
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            target.setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }

    private void doParse() {
        runTask("Parse", () -> {
            boolean mock = applyMock();
            String pdf = requirePdf();
            FileUtil files = ctx.getBean(FileUtil.class);
            files.requirePdf(pdf);
            if (mock) {
                return """
                        【Mock 解析结果】
                        姓名：张三
                        电话：13800000000
                        邮箱：zhangsan@example.com
                        城市：杭州
                        教育：浙江大学 · 计算机科学与技术 · 本科 · 2020
                        经历：示例科技 · 后端工程师 · 2021-至今 · Spring Boot 与大模型 API
                        技能：Java, Spring Boot, MySQL, Redis, Docker
                        """.trim();
            }
            return ctx.getBean(PdfParseService.class).parse(pdf);
        });
    }

    private void doExtract() {
        runTask("Extract", () -> {
            boolean mock = applyMock();
            String pdf = requirePdf();
            ResumeStructDTO dto = ctx.getBean(ResumePipelineService.class).extractFromPdf(pdf, mock);
            return ctx.getBean(JsonSchemaUtil.class).toPrettyJson(dto);
        });
    }

    private void doScore() {
        runTask("Score", () -> {
            boolean mock = applyMock();
            String pdf = requirePdf();
            String jd = requireJd(jdField, "请选择 JD 文件 / Please choose a JD file");
            ResumePipelineService pipeline = ctx.getBean(ResumePipelineService.class);
            JsonSchemaUtil json = ctx.getBean(JsonSchemaUtil.class);
            HtmlReportService html = ctx.getBean(HtmlReportService.class);
            FileUtil files = ctx.getBean(FileUtil.class);

            ResumeStructDTO resume = pipeline.extractFromPdf(pdf, mock);
            ScoreResultDTO score = pipeline.scoreResume(resume, files.readText(jd), mock);
            Path out = Path.of("examples", "desktop-score.html").toAbsolutePath().normalize();
            Files.createDirectories(out.getParent());
            String report = html.renderScore(pdf, jd, resume, score);
            files.writeText(out.toString(), report);
            lastHtml.set(out);
            return json.toPrettyJson(score) + "\n\nHTML report / 报告: " + out;
        });
    }

    private void doCompare() {
        runTask("Compare", () -> {
            boolean mock = applyMock();
            String pdf = requirePdf();
            String jd1 = requireJd(jdField, "请选择 JD1 / Please choose JD1");
            String jd2 = jd2Field.getText() == null ? "" : jd2Field.getText().trim();
            if (jd2.isBlank()) {
                throw new IllegalArgumentException("对比需要第二个 JD / Compare needs JD2");
            }
            ResumePipelineService pipeline = ctx.getBean(ResumePipelineService.class);
            FileUtil files = ctx.getBean(FileUtil.class);
            HtmlReportService html = ctx.getBean(HtmlReportService.class);
            JsonSchemaUtil json = ctx.getBean(JsonSchemaUtil.class);

            ResumeStructDTO resume = pipeline.extractFromPdf(pdf, mock);
            java.util.ArrayList<CompareResultDTO.JdScoreItem> items = new java.util.ArrayList<>();
            items.add(scoreItem(pipeline, files, resume, jd1, mock));
            items.add(scoreItem(pipeline, files, resume, jd2, mock));
            items.sort((a, b) -> Integer.compare(b.getScore().getOverallScore(), a.getScore().getOverallScore()));

            CompareResultDTO result = CompareResultDTO.builder()
                    .schemaVersion("2.0")
                    .resumePath(pdf)
                    .candidateName(resume.getName())
                    .items(items)
                    .recommendedJd(items.get(0).getJdTitle())
                    .recommendedScore(items.get(0).getScore().getOverallScore())
                    .build();

            Path out = Path.of("examples", "desktop-compare.html").toAbsolutePath().normalize();
            Files.createDirectories(out.getParent());
            files.writeText(out.toString(), html.renderCompare(result));
            lastHtml.set(out);
            return json.toPrettyJson(result) + "\n\nHTML report / 报告: " + out;
        });
    }

    private CompareResultDTO.JdScoreItem scoreItem(ResumePipelineService pipeline, FileUtil files,
                                                   ResumeStructDTO resume, String jdPath, boolean mock) {
        String jdText = files.readText(jdPath);
        ScoreResultDTO score = pipeline.scoreResume(resume, jdText, mock);
        String title = Path.of(jdPath).getFileName().toString();
        for (String line : jdText.split("\\R")) {
            String t = line.trim();
            if (t.startsWith("岗位") || t.startsWith("职位")) {
                title = t.replaceFirst("^岗位[:：]?", "").replaceFirst("^职位[:：]?", "").trim();
                break;
            }
        }
        return CompareResultDTO.JdScoreItem.builder()
                .jdPath(jdPath)
                .jdTitle(title)
                .score(score)
                .build();
    }

    private void openLastHtml() {
        Path p = lastHtml.get();
        if (p == null || !Files.exists(p)) {
            JOptionPane.showMessageDialog(this, "还没有生成报告，请先评分或对比。\nNo report yet. Run Score/Compare first.");
            return;
        }
        try {
            Desktop.getDesktop().browse(p.toUri());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "无法打开: " + ex.getMessage());
        }
    }

    private boolean applyMock() {
        boolean mock = mockBox.isSelected();
        ctx.getBean(MockAiConfig.class).setEnabled(mock);
        return mock;
    }

    private String requirePdf() {
        String pdf = pdfField.getText() == null ? "" : pdfField.getText().trim();
        if (pdf.isBlank()) {
            throw new IllegalArgumentException("请选择简历 PDF / Please choose a resume PDF");
        }
        return pdf;
    }

    private String requireJd(JTextField field, String message) {
        String jd = field.getText() == null ? "" : field.getText().trim();
        if (jd.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return jd;
    }

    private void runTask(String name, SupplierWithException<String> supplier) {
        setBusy(true, name + " running...");
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                return supplier.get();
            }

            @Override
            protected void done() {
                try {
                    String result = get();
                    output.setText(result);
                    output.setCaretPosition(0);
                    setBusy(false, name + " done / 完成");
                } catch (Exception ex) {
                    Throwable root = ex;
                    while (root.getCause() != null && root.getCause() != root) {
                        root = root.getCause();
                    }
                    output.setText("[错误 / Error]\n" + root.getMessage());
                    setBusy(false, name + " failed / 失败");
                    JOptionPane.showMessageDialog(ResumeDesktopFrame.this,
                            root.getMessage(), name, JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void setBusy(boolean busy, String msg) {
        progress.setIndeterminate(busy);
        progress.setString(busy ? "Working..." : "");
        status.setText(msg);
    }

    @FunctionalInterface
    private interface SupplierWithException<T> {
        T get() throws Exception;
    }
}
