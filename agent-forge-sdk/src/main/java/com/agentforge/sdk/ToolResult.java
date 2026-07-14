package com.agentforge.sdk;

/**
 * 工具执行结果
 */
public record ToolResult(
        String callId,
        boolean success,
        Object output,                          // 工具返回的原始数据
        String errorMessage,
        long latencyMs
) {
    public static ToolResult success(String callId, Object output, long latencyMs) {
        return new ToolResult(callId, true, output, null, latencyMs);
    }

    public static ToolResult failure(String callId, String errorMessage, long latencyMs) {
        return new ToolResult(callId, false, null, errorMessage, latencyMs);
    }
}
