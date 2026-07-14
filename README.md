# AgentForge — Spring AI Agent 架构原型

[![Java](https://img.shields.io/badge/Java-21_LTS-orange)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-brightgreen)](https://spring.io/projects/spring-boot)
[![Spring AI](https://img.shields.io/badge/Spring%20AI-1.0.0--M6-blue)](https://spring.io/projects/spring-ai)
[![DeepSeek](https://img.shields.io/badge/Model-DeepSeek-green)](https://deepseek.com)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![Build](https://img.shields.io/badge/Build-SUCCESS-brightgreen)]()

基于 Spring AI Function Calling 的 Agent 架构原型，展示如何用 Java 构建能自主选择工具、检索知识、并行协作的 AI Agent。

> **当前阶段：Architecture Prototype** — 核心路径真实可用，部分模块为占位实现。详见下方[完成度说明](#当前完成度)。

## 核心理念

Agent 自主决策 > 预设流程图。用 Spring AI 原生 Function Calling 替代手动字符串解析。

## 已验证能力（DeepSeek 实测 3/3 通过）

| 场景 | 耗时 | 工具调用 | 状态 |
|------|------|---------|------|
| 自我介绍 | 1.7s | — | ✅ |
| 查询时间 | 2.3s | get_current_time | ✅ |
| 工单投诉分析 | 9.4s | get_current_time + query_database + classify_intent | ✅ |

## 当前完成度

| 模块 | 状态 | 说明 |
|------|------|------|
| **ReactAgent + Function Calling** | ✅ 真实 | Spring AI ChatClient.defaultTools()，LLM 自主选择工具 |
| **ToolRegistrar** | ✅ 真实 | 4 个 FunctionCallback，条件符合 Spring AI 规范 |
| **RAG Pipeline** | ⚠️ 基础 | chunk + 混合检索 + 重排序框架完整，缺少 Query Rewrite / HyDE |
| **pgvector 知识库** | ✅ 真实 | EmbeddingModel + pgvector HNSW，非 Mock |
| **Memory 语义检索** | ⚠️ 基础 | 存储结构完整，语义检索依赖 EmbeddingModel（已接但未深度优化） |
| **OpenTelemetry 观测** | ✅ 真实 | Span 创建 + OTLP 导出 + Jaeger |
| **多 Agent 编排** | ✅ 真实 | VirtualThreads 并行执行 |
| **Plan-Execute / Reflection** | ⚠️ Prompt 变体 | 通过 system prompt 控制行为，非独立引擎实现 |
| **query_database 工具** | ⚠️ 安全校验 | 校验 SQL 合法性，不执行真实数据库查询 |
| **search_knowledge 工具** | ⚠️ 占位 | 返回空结果，生产需对接向量库 |
| **classify_intent 工具** | ⚠️ 规则匹配 | 关键词分类 + 模拟置信度，生产应换 LLM 分类 |

## 技术栈

| 层次 | 技术 | 说明 |
|------|------|------|
| Java | 21 LTS (Liberica JDK) | Virtual Threads |
| 框架 | Spring Boot 3.3.5 + Spring AI 1.0.0-M6 | ChatClient + EmbeddingModel |
| Agent | ReactAgent (Spring AI Function Calling) | `.defaultTools()` 零字符串解析 |
| 模型 | DeepSeek-chat (OpenAI 兼容) | 已实测验证 |
| 向量库 | pgvector HNSW / H2 降级 | @Profile 切换 |
| 观测 | OpenTelemetry → OTLP → Jaeger | Span 级追踪 |

## 启动

```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/liberica-jdk-21.jdk/Contents/Home
cd /Users/shanxing/agent-forge
mvn install -DskipTests
cd agent-forge-server
DEEPSEEK_API_KEY=sk-your-key mvn spring-boot:run -Dspring-boot.run.profiles=dev
# → http://localhost:8084/api/agent/health
```

## 项目结构

```
agent-forge/
├── agent-forge-sdk/          # DTO: AgentResult, TokenUsage, ToolCall, EpisodicEntry...
├── agent-forge-server/       # 核心引擎
│   ├── engine/agent/         # AgentLoop, ReactAgent, AgentFactory
│   ├── engine/tool/          # ToolRegistrar (FunctionCallback 注册)
│   ├── engine/knowledge/     # PgVectorKnowledgeBase (EmbeddingModel+pgvector)
│   ├── engine/rag/           # RagPipeline (chunk/hybrid/rerank)
│   ├── engine/memory/        # MemoryManager (Redis/composite/dev)
│   ├── engine/orchestrator/  # MultiAgentOrchestrator (VirtualThreads)
│   ├── engine/eval/          # EvaluationFramework
│   ├── observer/             # AgentObserver (OpenTelemetry Span)
│   └── service/              # AgentService, TicketAnalysisService
├── agent-forge-ui/           # React + Ant Design 控制台
└── docker/                   # PG + Redis + Jaeger 配置
```

## API

| 端点 | 方法 | 说明 |
|------|------|------|
| `/api/agent/execute` | POST | 执行 Agent |
| `/api/agent/execute/stream` | GET | SSE 流式 |
| `/api/agent/orchestrate` | POST | 多 Agent 并行 |
| `/api/agent/types` | GET | Agent 类型列表 |
| `/api/agent/metrics` | GET | 运行指标 |
| `/api/agent/health` | GET | 健康检查 |
| `/api/tools` | GET | 已注册工具 |
| `/api/ticket/analyze` | POST | 工单分析 |
| `/api/knowledge/{name}/ingest` | POST | 知识摄入 |
| `/api/knowledge/{name}/search` | GET | 语义检索 |
| `/api/eval/run` | POST | 回测评测 |

## License

Apache License 2.0 — 详见 [LICENSE](LICENSE)
