package com.agentforge.sdk;

import java.time.Instant;
import java.util.Map;

public record SemanticEntry(
        String id, String content, double[] embedding,
        Map<String, Object> metadata, double similarity, Instant timestamp
) {
    public static SemanticEntry of(String content, double[] embedding, Map<String, Object> metadata) {
        return new SemanticEntry(null, content, embedding, metadata, 0.0, Instant.now());
    }
}
