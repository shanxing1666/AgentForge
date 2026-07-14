package com.agentforge.sdk;

import java.time.Instant;
import java.util.Map;

public record EpisodicEntry(
        String sessionId, String agentId,
        String input, String output,
        boolean success, long latencyMs,
        Map<String, Object> metadata, Instant timestamp
) {
    public static EpisodicEntry of(String sessionId, String agentId,
                                    String input, String output,
                                    boolean success, long latencyMs) {
        return new EpisodicEntry(sessionId, agentId, input, output, success, latencyMs, Map.of(), Instant.now());
    }
}
