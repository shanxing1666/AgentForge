package com.agentforge.sdk;

import java.util.Map;

/**
 * 工具调用 — Agent 发起的一次工具调用请求
 */
public record ToolCall(
        String toolName,
        Map<String, Object> parameters,
        String callId                            // 唯一调用ID，关联 tracing
) {
    public static ToolCall of(String toolName, Map<String, Object> parameters) {
        return new ToolCall(toolName, parameters, java.util.UUID.randomUUID().toString());
    }
}
