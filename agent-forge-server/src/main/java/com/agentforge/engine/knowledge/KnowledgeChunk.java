package com.agentforge.engine.knowledge;

import java.time.Instant;
import java.util.Map;

/**
 * 知识块 — RAG 检索返回的最小知识单元
 */
public record KnowledgeChunk(
        String id,
        String content,
        Map<String, Object> metadata,
        double relevanceScore,         // 与查询的相关度分数
        Instant ingestedAt
) {}
