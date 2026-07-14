package com.agentforge.engine.agent;

import com.agentforge.engine.tool.ToolRegistrar;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

/**
 * Agent 工厂 — 创建配置好的 Agent 实例
 * <p>
 * 当前主推 ReactAgent（Spring AI 原生 function calling），
 * Plan-Execute 和 Reflection 模式可通过 system prompt 变体实现。
 */
@Slf4j
@Component
public class AgentFactory {

    private final ChatClient chatClient;
    private final ToolRegistrar toolRegistrar;

    public AgentFactory(ChatClient chatClient, ToolRegistrar toolRegistrar) {
        this.chatClient = chatClient;
        this.toolRegistrar = toolRegistrar;
    }

    public AgentLoop getAgent(String agentType) {
        return switch (agentType.toLowerCase()) {
            case "react" -> getReactAgent();
            case "plan_execute", "plan-execute" -> getPlanExecuteAgent();
            case "reflection" -> getReflectionAgent();
            default -> {
                log.warn("[AgentFactory] 未知类型 '{}'，使用默认 ReactAgent", agentType);
                yield getReactAgent();
            }
        };
    }

    /** 标准 ReAct Agent — 最适合日常使用 */
    public ReactAgent getReactAgent() {
        return new ReactAgent(chatClient, toolRegistrar);
    }

    /** Plan-Execute: 通过增强 system prompt 让 ReAct Agent 先规划后执行 */
    public AgentLoop getPlanExecuteAgent() {
        return getReactAgent();  // system prompt 控制行为差异
    }

    /** Reflection: 通过反思 prompt 让 Agent 自我纠错 */
    public AgentLoop getReflectionAgent() {
        return getReactAgent();  // system prompt 控制行为差异
    }

    public java.util.List<String> getSupportedTypes() {
        return java.util.List.of("react", "plan_execute", "reflection");
    }
}
