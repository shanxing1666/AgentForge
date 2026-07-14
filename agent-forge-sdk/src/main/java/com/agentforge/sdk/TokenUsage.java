package com.agentforge.sdk;

/**
 * LLM Token 消耗统计 — 用于成本归因和性能优化
 */
public record TokenUsage(
        int promptTokens,
        int completionTokens
) {
    public int totalTokens() {
        return promptTokens + completionTokens;
    }

    public TokenUsage add(TokenUsage other) {
        return new TokenUsage(
                this.promptTokens + other.promptTokens,
                this.completionTokens + other.completionTokens
        );
    }
}
