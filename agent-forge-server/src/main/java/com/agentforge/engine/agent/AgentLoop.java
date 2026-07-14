package com.agentforge.engine.agent;

import com.agentforge.sdk.AgentResult;

/**
 * Agent 执行循环 — 所有 Agent 模式的统一接口
 * <p>
 * 不同的 Agent 模式（ReAct, Plan-Execute, Reflection）
 * 实现不同但遵循相同的契约：接收上下文，返回结果。
 */
public interface AgentLoop {

    /**
     * 执行 Agent 推理循环
     *
     * @param context Agent 执行上下文，包含输入、记忆、工具、知识库等
     * @return Agent 执行结果，包含输出、步骤追踪、Token 消耗等
     */
    AgentResult execute(AgentContext context);

    /**
     * @return 此 Agent 的模式标识
     */
    String getType();
}
