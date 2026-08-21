package com.resume.cli.service;

import com.resume.cli.dto.CompareResultDTO;
import com.resume.cli.dto.ScoreResultDTO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 多 JD 雷达图 SVG（纯矢量，无前端依赖）。
 */
@Service
public class RadarChartService {

    private static final String[] AXIS = {"总分", "技能", "经验", "学历", "置信度"};
    private static final String[] COLORS = {"#0f766e", "#b45309", "#7c3aed", "#0369a1", "#be123c", "#15803d"};

    public String renderSvg(CompareResultDTO compare) {
        int size = 420;
        int cx = size / 2;
        int cy = size / 2;
        int radius = 140;
        int axes = AXIS.length;

        StringBuilder sb = new StringBuilder();
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(size)
                .append("\" height=\"").append(size + 80)
                .append("\" viewBox=\"0 0 ").append(size).append(" ").append(size + 80).append("\">");
        sb.append("<rect width=\"100%\" height=\"100%\" fill=\"#fffdf8\"/>");

        // grid rings
        for (int ring = 1; ring <= 4; ring++) {
            double r = radius * ring / 4.0;
            sb.append(polygon(cx, cy, r, axes, "#e7e0d4", "none", 1));
        }
        // axes
        for (int i = 0; i < axes; i++) {
            double angle = angleOf(i, axes);
            double x = cx + radius * Math.cos(angle);
            double y = cy + radius * Math.sin(angle);
            sb.append("<line x1=\"").append(cx).append("\" y1=\"").append(cy)
                    .append("\" x2=\"").append(fmt(x)).append("\" y2=\"").append(fmt(y))
                    .append("\" stroke=\"#d6d3d1\" stroke-width=\"1\"/>");
            double lx = cx + (radius + 28) * Math.cos(angle);
            double ly = cy + (radius + 28) * Math.sin(angle);
            sb.append("<text x=\"").append(fmt(lx)).append("\" y=\"").append(fmt(ly))
                    .append("\" text-anchor=\"middle\" dominant-baseline=\"middle\" font-size=\"13\" fill=\"#44403c\">")
                    .append(AXIS[i]).append("</text>");
        }

        List<CompareResultDTO.JdScoreItem> items = compare.getItems() == null ? List.of() : compare.getItems();
        for (int idx = 0; idx < items.size(); idx++) {
            ScoreResultDTO s = items.get(idx).getScore();
            double[] vals = {
                    norm(s.getOverallScore()),
                    norm(s.getSkillScore()),
                    norm(s.getExperienceScore()),
                    norm(s.getEducationScore()),
                    s.getConfidence() == null ? 0.5 : Math.max(0, Math.min(1, s.getConfidence()))
            };
            String color = COLORS[idx % COLORS.length];
            String points = points(cx, cy, radius, vals);
            sb.append("<polygon points=\"").append(points)
                    .append("\" fill=\"").append(color).append("33\" stroke=\"").append(color)
                    .append("\" stroke-width=\"2\"/>");
        }

        // legend
        int legendY = size + 10;
        for (int idx = 0; idx < items.size(); idx++) {
            String color = COLORS[idx % COLORS.length];
            String label = items.get(idx).getJdTitle();
            if (label == null || label.isBlank()) {
                label = items.get(idx).getJdPath();
            }
            int x = 24 + idx * 130;
            sb.append("<rect x=\"").append(x).append("\" y=\"").append(legendY)
                    .append("\" width=\"12\" height=\"12\" fill=\"").append(color).append("\"/>");
            sb.append("<text x=\"").append(x + 18).append("\" y=\"").append(legendY + 11)
                    .append("\" font-size=\"12\" fill=\"#292524\">")
                    .append(escape(truncate(label, 14))).append("</text>");
        }
        sb.append("</svg>");
        return sb.toString();
    }

    private static double norm(Integer score) {
        if (score == null) return 0;
        return Math.max(0, Math.min(100, score)) / 100.0;
    }

    private static double angleOf(int i, int n) {
        // start from top
        return -Math.PI / 2 + (2 * Math.PI * i / n);
    }

    private static String polygon(int cx, int cy, double r, int n, String stroke, String fill, int sw) {
        StringBuilder pts = new StringBuilder();
        for (int i = 0; i < n; i++) {
            double a = angleOf(i, n);
            if (i > 0) pts.append(' ');
            pts.append(fmt(cx + r * Math.cos(a))).append(',').append(fmt(cy + r * Math.sin(a)));
        }
        return "<polygon points=\"" + pts + "\" fill=\"" + fill + "\" stroke=\"" + stroke
                + "\" stroke-width=\"" + sw + "\"/>";
    }

    private static String points(int cx, int cy, int radius, double[] vals) {
        List<String> pts = new ArrayList<>();
        for (int i = 0; i < vals.length; i++) {
            double a = angleOf(i, vals.length);
            double r = radius * vals[i];
            pts.add(fmt(cx + r * Math.cos(a)) + "," + fmt(cy + r * Math.sin(a)));
        }
        return String.join(" ", pts);
    }

    private static String fmt(double v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }

    private static String truncate(String s, int n) {
        if (s == null) return "";
        return s.length() <= n ? s : s.substring(0, n - 1) + "…";
    }

    private static String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
