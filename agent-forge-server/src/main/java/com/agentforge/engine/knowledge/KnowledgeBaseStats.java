package com.agentforge.engine.knowledge;

/**
 * 知识库统计数据
 */
public record KnowledgeBaseStats(
        String name,
        int documentCount,
        int chunkCount,
        long totalChars
) {}
