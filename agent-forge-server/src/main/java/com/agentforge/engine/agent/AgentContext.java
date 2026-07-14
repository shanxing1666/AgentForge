package com.agentforge.engine.agent;

import com.agentforge.engine.memory.MemoryManager;
import com.agentforge.engine.knowledge.KnowledgeBase;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Agent 执行上下文 — 贯穿整个 Agent 生命周期
 * <p>
 * 包含输入数据、可用的记忆管理器、工具列表、知识库、
 * 推理策略等。Agent 在每个 step 中读写此上下文。
 */
@Data
@Builder
public class AgentContext {

    /** 执行ID */
    @Builder.Default
    private String executionId = UUID.randomUUID().toString();

    /** Trace ID (OpenTelemetry) */
    @Builder.Default
    private String traceId = UUID.randomUUID().toString();

    /** 用户输入 / 任务目标 */
    private String input;

    /** 系统提示词 */
    private String systemPrompt;

    /** 对话历史（多轮交互） */
    @Builder.Default
    private List<Map<String, String>> conversationHistory = List.of();

    /** 记忆管理器 */
    private MemoryManager memoryManager;

    /** 最大推理步数 */
    @Builder.Default
    private int maxSteps = 20;

    /** 模型配置 */
    @Builder.Default
    private ModelConfig modelConfig = new ModelConfig();

    /** 运行时变量（Agent 在执行过程中写入） */
    @Builder.Default
    private Map<String, Object> variables = new java.util.HashMap<>();

    /** 已执行的步骤记录 */
    @Builder.Default
    private List<com.agentforge.sdk.AgentStepRecord> steps = new java.util.ArrayList<>();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ModelConfig {
        @Builder.Default private String provider = "openai";
        @Builder.Default private String model = "gpt-4o";
        @Builder.Default private double temperature = 0.7;
        @Builder.Default private int maxTokens = 4096;
    }

    public void addStep(com.agentforge.sdk.AgentStepRecord step) {
        this.steps.add(step);
    }
}
