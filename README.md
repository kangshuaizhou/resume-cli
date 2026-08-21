# resume-cli 2.1 · AI 简历解析（CLI + Desktop 双方案）

Java 17 + Spring Boot 3.2 + Picocli + Swing Desktop。  
**同一套业务引擎，两种交付形态：命令行 / 桌面可视化。**

> 定位：高水平全栈笔试 / Demo。笔试评分以 CLI 三命令为准；Desktop 为加分展示。

---

## 双方案怎么选

| 方案 | 入口 | 适用 |
|------|------|------|
| **A. CLI（主交付）** | `java -jar target/resume-cli.jar` | 笔试必交、演示视频主线 |
| **B. Desktop（加分）** | `.\run-desktop.bat` | 可视化选文件、一键评分/对比、打开 HTML 报告 |

Desktop **不重写业务**，直接复用 CLI 的 Spring 服务（parse/extract/score/compare）。

---

## 项目简介

| 命令 | 说明 |
|------|------|
| `parse` | PDF 文本解析（OCR / Vision 降级） |
| `extract` | 结构化抽取（教育/经历/项目/年限） |
| `score` | 混合打分：启发式 + LLM + 证据链 |
| `rank` | 多简历 vs 同一 JD 排行榜 |
| `compare` | 同一简历 vs 多个 JD，SVG 雷达图对比 |
| `anonymize` | 去标识化导出 |
| `stats` | 本地 AI/打分指标 |

---

## 差异化能力

1. 启发式技能覆盖 + 年限/学历规则（可复现）
2. LLM 混合校准，失败自动降级
3. `matched_skills` / `missing_skills` / `evidence`
4. `rank` / `compare` / HTML 报告
5. `anonymize` 隐私脱敏
6. WireMock 契约测试
7. `stats` 本地可观测
8. **Desktop 薄壳**：同一引擎的图形界面

---

## 技术选型

| 层级 | 技术 |
|------|------|
| 语言 | Java 17 |
| 框架 | Spring Boot 3.2（非 Web） |
| CLI | Picocli（中英双语帮助） |
| Desktop | Swing（系统外观，易打进 fat jar） |
| PDF / OCR | PDFBox 3 + Tess4J / Vision |
| HTTP | JDK HttpClient |
| 测试 | JUnit5 + WireMock 3 |

---

## 环境变量

```powershell
copy .env.example .env
```

填任一 API Key 即可；也可用 `--mock` / 桌面勾选 Mock。

---

## 方案 A：CLI

```bash
mvn -DskipTests package
java -jar target/resume-cli.jar --help
java -jar target/resume-cli.jar score ./examples/sample.pdf --jd ./examples/jd.txt --mock
```

Windows：`.\run.bat mock`

---

## 方案 B：Desktop

```powershell
mvn -DskipTests package
.\run-desktop.bat
```

或：

```powershell
java -Dloader.main=com.resume.cli.desktop.ResumeDesktopMain -jar target\resume-cli.jar
```

界面：选 PDF/JD → Mock → 解析/抽取/评分/对比 → 打开 HTML 报告。

---

## 测试

```bash
mvn test
```

---

## 已知问题

1. 非生产 ATS。
2. Desktop 为演示薄壳；批量处理仍建议 CLI。
3. 演示视频与 GitHub 需自行完成。

---

## License

MIT
