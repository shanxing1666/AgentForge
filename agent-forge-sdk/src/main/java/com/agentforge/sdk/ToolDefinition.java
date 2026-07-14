package com.agentforge.sdk;

import java.util.Map;

/**
 * 工具定义 — Agent 可调用的工具元数据
 */
public record ToolDefinition(
        String name,
        String description,
        ToolType type,                         // mcp | builtin | http
        String endpoint,                        // MCP 端点 或 HTTP URL
        Map<String, Object> schema,            // JSON Schema 参数定义
        Map<String, Object> config              // 认证、超时等配置
) {
    public enum ToolType { MCP, BUILTIN, HTTP }
}
