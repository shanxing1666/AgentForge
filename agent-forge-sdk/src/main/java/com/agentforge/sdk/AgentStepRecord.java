package com.agentforge.sdk;

import java.util.Map;

/**
 * Agent 单步执行记录 — 追踪每一次 thinking / action / observation
 */
public record AgentStepRecord(
        int stepIndex,
        StepType stepType,                     // reasoning | action | observation | reflection
        String thought,                        // 模型推理内容
        String action,                         // 决定执行的动作
        Map<String, Object> actionInput,       // 动作参数
        Map<String, Object> observation,       // 工具返回结果
        String status,                         // running | success | failed
        long latencyMs,
        TokenUsage tokenUsage
) {
    public enum StepType { REASONING, ACTION, OBSERVATION, REFLECTION }

    public static AgentStepRecord thinking(int index, String thought) {
        return new AgentStepRecord(index, StepType.REASONING, thought, null, null, null, "success", 0, new TokenUsage(0, 0));
    }

    public static AgentStepRecord action(int index, String action, Map<String, Object> input, long latencyMs) {
        return new AgentStepRecord(index, StepType.ACTION, null, action, input, null, "success", latencyMs, new TokenUsage(0, 0));
    }

    public static AgentStepRecord observation(int index, Map<String, Object> result, long latencyMs) {
        return new AgentStepRecord(index, StepType.OBSERVATION, null, null, null, result, "success", latencyMs, new TokenUsage(0, 0));
    }

    public static AgentStepRecord reflection(int index, String thought) {
        return new AgentStepRecord(index, StepType.REFLECTION, thought, null, null, null, "success", 0, new TokenUsage(0, 0));
    }
}
