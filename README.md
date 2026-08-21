# resume-cli 2.1 · AI 简历解析与混合匹配 CLI

Java 17 + Spring Boot 3.2 + Picocli。  
**可解释启发式 + LLM + 证据链 + 批量排名 + 多 JD 雷达对比 + 去标识化 + WireMock 契约测试。**

> 定位：高水平全栈笔试 / Demo。不是完整 ATS 生产系统。

---

## 项目简介

| 命令 | 说明 |
|------|------|
| `parse` | PDF 文本解析（OCR / Vision 降级） |
| `extract` | 结构化抽取（教育/经历/项目/年限） |
| `score` | 混合打分：启发式 + LLM + 证据链 |
| `rank` | 多简历 vs 同一 JD 排行榜 |
| `compare` | **同一简历 vs 多个 JD，SVG 雷达图对比** |
| `anonymize` | **去标识化导出**（姓名/电话/邮箱/公司/学校） |
| `stats` | 本地 AI/打分指标 |

---

## 差异化能力

1. 启发式技能覆盖 + 年限/学历规则（可复现）
2. LLM 混合校准，失败自动降级
3. `matched_skills` / `missing_skills` / `evidence`
4. `rank` 批量排序 + HTML/MD 报告
5. **`compare` 多 JD 雷达图**（纯 SVG，无前端依赖）
6. **`anonymize` 隐私脱敏**，保留技能信号
7. **WireMock 契约测试**：验证 AI HTTP 调用与故障转移
8. `stats` 本地 JSONL 可观测

---

## 技术选型

| 层级 | 技术 |
|------|------|
| 语言 | Java 17 |
| 框架 | Spring Boot 3.2（非 Web CLI） |
| CLI | Picocli |
| PDF / OCR | PDFBox 3 + Tess4J / Vision |
| HTTP | JDK HttpClient |
| 测试 | JUnit5 + WireMock 3 |
| 构建 | Maven / Makefile / Docker |

---

## 环境变量

```powershell
copy .env.example .env
```

`ZHIPU_API_KEY` / `OPENAI_API_KEY` / `DEEPSEEK_API_KEY` / `DASHSCOPE_API_KEY` 任一即可。`.env` 已 gitignore。

---

## 安装与运行

```bash
mvn -DskipTests package
java -jar target/resume-cli.jar --help
```

### Mock 演示

```bash
java -jar target/resume-cli.jar score ./examples/sample.pdf --jd ./examples/jd.txt --mock -f html -o ./examples/score.html
java -jar target/resume-cli.jar compare ./examples/sample.pdf --jd ./examples/jd.txt --jd ./examples/jd-backend.txt --mock -f html -o ./examples/compare.html
java -jar target/resume-cli.jar anonymize ./examples/sample.pdf --mock -o ./examples/anon.json
java -jar target/resume-cli.jar stats
```

---

## CLI

```
resume-cli parse|extract|score|rank|compare|anonymize|stats ...
resume-cli compare <pdf> --jd <a.txt> --jd <b.txt> [--mock] [-f html] [-o out.html]
resume-cli anonymize <pdf> [--mock] [-o anon.json]
```

---

## 测试

```bash
mvn test
```

含：PDF / JSON / 启发式 / 缓存 / 脱敏 / 雷达 SVG / **WireMock AI 契约** / Mock 流水线。

---

## 已知问题

1. 非生产 ATS（无权限/审计/配额）。
2. mock 下多文件 `rank` 结构化结果相同；真实 Key 才有区分度。
3. 启发式词典无法覆盖全部技能别名。
4. GitHub 公开仓与演示视频需自行推送/录制。

---

## License

MIT
