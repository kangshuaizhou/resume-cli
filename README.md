# resume-cli · AI 简历解析命令行工具

Java 17 + Spring Boot 3.2 + Picocli 实现的 AI 简历解析 CLI。  
支持 PDF 解析 / OCR 扫描件、AI 文本清洗、结构化抽取（含工作经历）、JD 匹配打分，以及本地打分缓存与多模型故障转移。

> 定位：可运行、可演示的全栈 CLI Demo（招聘笔试题）。不是完整招聘生产系统。

---

## 项目简介

在招聘流程中快速理解候选人简历并判断岗位匹配度。本工具提供三条核心命令：

| 命令 | 说明 |
|------|------|
| `parse` | 读取 PDF 提取文本；扫描件自动 OCR / 多模态识别；支持文件夹批量 |
| `extract` | 清洗 Agent → 结构化抽取 Agent；JSON Schema 校验与自动修复重试 |
| `score` | 解析→抽取→JD 匹配打分；动态权重；相同输入指纹命中可跳过 AI |

---

## 技术选型

| 层级 | 技术 |
|------|------|
| 语言 / 运行时 | Java 17 |
| 框架 | Spring Boot 3.2（非 Web CLI） |
| 命令行 | Picocli |
| PDF | Apache PDFBox 3 |
| OCR（可选） | Tess4J / 多模态 Vision API |
| HTTP | JDK `HttpClient`（OpenAI 兼容协议） |
| 校验 | Jakarta Validation + Jackson |
| 构建 | Maven / Makefile / Docker |

**未引入 Spring Cloud / WebFlux**：CLI 场景不需要服务发现与响应式 Web，避免无用依赖膨胀。

---

## 已实现功能

1. `parse` / `extract` / `score` 三命令 + `--help`
2. PDF 异常分类：不存在 / 非 PDF / 魔数校验失败 / 无法读取 / 文本为空
3. AI 结构化抽取（含 `experience` 工作经历）与 JD 评分 JSON 输出
4. JSON 自动修复重试（最多 2 次）
5. 多模型路由 + 故障转移（OpenAI / DeepSeek / 通义 / 智谱）
6. HTTP 429/5xx 指数退避重试
7. `--mock` 无 API Key 完整演示
8. `--output` / `-o` 保存结果
9. 打分缓存：SHA-256 精确指纹命中、TTL、容量上限、手机号/邮箱脱敏落盘
10. Dockerfile + Makefile + `run.ps1` / `run.bat`
11. 单元测试 + Mock 流水线集成测试

---

## 环境变量配置

**推荐：本地 `.env`（已 gitignore）**

```powershell
copy .env.example .env
# 编辑 .env，至少填一个 Key
```

| 变量 | 说明 |
|------|------|
| `ZHIPU_API_KEY` | 智谱（默认主模型） |
| `OPENAI_API_KEY` | OpenAI |
| `DEEPSEEK_API_KEY` | DeepSeek |
| `DASHSCOPE_API_KEY` | 通义千问 |
| `RESUME_AI_PRIMARY` | 主模型：`glm` / `openai` / `deepseek` / `qwen` |

也可用当前终端环境变量（会话级）。**不要**把密钥写进 `application.yml` 或提交到 Git。

---

## 安装与运行

### 依赖

- JDK 17+
- Maven 3.8+
- （可选）Docker / Tesseract OCR

### 打包

```bash
mvn -DskipTests package
# 或
make build
```

产物：`target/resume-cli.jar`

### Mock 演示（无需 API Key）

```bash
java -jar target/resume-cli.jar parse ./examples/sample.pdf --mock
java -jar target/resume-cli.jar extract ./examples/sample.pdf --mock --output ./examples/result.json
java -jar target/resume-cli.jar score ./examples/sample.pdf --jd ./examples/jd.txt --mock --output ./examples/score.json
java -jar target/resume-cli.jar --help
```

Windows 一键：

```powershell
.\run.bat mock
```

### 真实 AI 调用

```bash
java -jar target/resume-cli.jar extract ./your-resume.pdf --output result.json
java -jar target/resume-cli.jar score ./your-resume.pdf --jd ./examples/jd.txt --output score.json
```

### Docker

```bash
docker build -t resume-cli:1.0.0 .
docker run --rm -v %CD%/examples:/data resume-cli:1.0.0 extract /data/sample.pdf --mock
docker run --rm -e ZHIPU_API_KEY=%ZHIPU_API_KEY% -v %CD%/examples:/data resume-cli:1.0.0 score /data/sample.pdf --jd /data/jd.txt
```

---

## CLI 命令说明

```
resume-cli parse   <pdf|dir> [--mock] [-o file]
resume-cli extract <pdf|dir> [--mock] [-o file]
resume-cli score   <pdf> --jd <jd.txt> [--mock] [-o file]
```

全局选项：

- `--mock`：离线演示，不调用 AI
- `--output` / `-o`：写入文件
- `-h` / `--help`：帮助

---

## 示例输入与输出

### extract 输出 Schema

```json
{
  "name": "张三",
  "phone": "13800000000",
  "email": "zhangsan@example.com",
  "city": "杭州",
  "education": [
    {
      "school": "浙江大学",
      "major": "计算机科学与技术",
      "degree": "本科",
      "graduation_time": "2020-06"
    }
  ],
  "experience": [
    {
      "company": "示例科技有限公司",
      "title": "后端工程师",
      "start_time": "2021-07",
      "end_time": "至今",
      "description": "..."
    }
  ],
  "skills": ["Java", "Spring Boot"]
}
```

### score 输出 Schema

```json
{
  "overall_score": 82,
  "skill_score": 88,
  "experience_score": 80,
  "education_score": 75,
  "skill_weight": 0.45,
  "experience_weight": 0.35,
  "education_weight": 0.2,
  "comment": "...",
  "interview_questions": ["..."]
}
```

---

## 工程结构

```
resume-cli/
├── Dockerfile
├── Makefile
├── README.md
├── pom.xml
├── examples/                 # sample.pdf / jd.txt
├── src/main/java/com/resume/cli
│   ├── command/              # Picocli 命令
│   ├── config/               # 多模型 / Mock / 缓存 / OCR
│   ├── service/              # PDF / Agent / 缓存
│   ├── prompt/               # 提示词
│   ├── dto/                  # 结构化 DTO + Validation
│   ├── exception/            # 分类异常
│   └── util/                 # JSON 修复 / 文件 / 日志
└── src/test/java             # 单测 + Mock 集成测
```

---

## 测试

```bash
mvn test
# 或
make test
```

覆盖：文件校验、PDF 解析、JSON 修复、缓存脱敏/指纹命中、Mock 抽取打分流水线。

---

## 常见错误提示

| 场景 | 终端提示 |
|------|----------|
| 文件不存在 | `[错误] [FILE_NOT_EXIST] ...` |
| 非 PDF / 魔数错误 | `[错误] [INVALID_PDF] ...` |
| PDF 损坏 | `[错误] [INVALID_PDF] PDF 无法读取: ...` |
| 无文本 | `[错误] [INVALID_PDF] PDF 文本为空: ...` |
| JD 为空 | `[错误] [FILE_EMPTY] ...` |
| AI 失败 | `[错误] [AI_API_FAIL] ...` |

Windows 终端若日志中文乱码，先执行 `chcp 65001`，或使用 `.\run.ps1`（脚本已切 UTF-8）。

---

## 已知问题或未完成内容

1. **非生产招聘系统**：无账号权限、无审计合规流水、无分布式限流与配额治理。
2. **OCR 依赖环境**：本机未安装 Tesseract / tessdata 时，扫描件依赖 Vision API；都失败则报文本为空。
3. **打分主观性**：分数来自大模型判断，相同简历多次调用可能略有波动；缓存仅对**完全相同**输入指纹命中。
4. **旧缓存文件**：历史 `faiss-like-index.json` 会在启动时迁移为 `score-cache.json`；结构不兼容的旧条目可能被忽略。
5. **中文 PDF 字体**：部分中文简历依赖系统字体，CI/精简镜像中可能抽取质量下降。
6. **提交材料**：演示视频需自行录制（安装 → parse → extract → score → 结构说明）；公开 GitHub 仓库需在有权限的账号下推送。

---

## License

MIT — 用于笔试 / 演示学习。
