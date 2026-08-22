# resume-cli · AI 简历解析 CLI

Java 17 + Spring Boot 3.2 + Picocli。笔试核心三命令：`parse` / `extract` / `score`。

---

## 快速开始

```powershell
mvn -DskipTests package
java -jar target/resume-cli.jar --help
java -jar target/resume-cli.jar score ./examples/kang-resume.pdf --jd ./examples/jd.txt --mock
```

Windows：

| 脚本 | 用途 |
|------|------|
| `.\正式演示.bat` 或 `.\demo.bat` | **录屏演示**（必做 5 项 + compare 雷达/rank/脱敏/stats/Desktop） |
| `.\run.bat mock` | 非交互快速跑通三命令 |
| `.\run-desktop.bat` | 单独启动桌面端 |

彩排：`.\demo.bat -Fast -SkipOpen -SkipDesktop`

---

## 命令

| 命令 | 说明 |
|------|------|
| `parse` | PDF 文本解析 |
| `extract` | 结构化 JSON 抽取 |
| `score` | JD 匹配评分（混合打分 + 证据链） |
| `rank` / `compare` / `anonymize` / `stats` | 扩展能力 |

---

## 配置

```powershell
copy .env.example .env
```

无 Key 可用 `--mock` 离线演示。

---

## 测试

```bash
mvn test
```

---

## License

MIT
