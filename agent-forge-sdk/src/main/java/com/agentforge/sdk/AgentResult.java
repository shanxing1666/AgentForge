package com.agentforge.sdk;

import java.util.List;
import java.util.Map;

/**
 * Agent 执行结果 — 统一的 Agent 输出结构
 */
public record AgentResult(
        boolean success,
        String output,                          // 最终文本输出
        Map<String, Object> data,                // 结构化输出数据
        List<AgentStepRecord> steps,             // 执行步骤追踪
        TokenUsage tokenUsage,                   // Token 消耗统计
        long latencyMs,                          // 总耗时(毫秒)
        String traceId,                          // OpenTelemetry Trace ID
        String errorMessage                      // 失败时的错误信息
) {
    public static AgentResult success(String output, Map<String, Object> data,
                                       List<AgentStepRecord> steps, TokenUsage usage,
                                       long latencyMs, String traceId) {
        return new AgentResult(true, output, data, steps, usage, latencyMs, traceId, null);
    }

    public static AgentResult failure(String errorMessage, List<AgentStepRecord> steps,
                                       TokenUsage usage, long latencyMs, String traceId) {
        return new AgentResult(false, null, null, steps, usage, latencyMs, traceId, errorMessage);
    }
}
