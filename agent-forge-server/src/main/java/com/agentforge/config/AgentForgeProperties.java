package com.agentforge.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * AgentForge 核心业务配置 — 从 application.yml 映射
 */
@Data
@Component
@ConfigurationProperties(prefix = "agentforge")
public class AgentForgeProperties {

    private AgentProperties agent = new AgentProperties();
    private MemoryProperties memory = new MemoryProperties();
    private RagProperties rag = new RagProperties();
    private ToolProperties tool = new ToolProperties();
    private EvalProperties eval = new EvalProperties();

    @Data
    public static class AgentProperties {
        private int maxSteps = 20;
        private Duration defaultTimeout = Duration.ofSeconds(300);
    }

    @Data
    public static class MemoryProperties {
        private long workingMemoryTtl = 3600;
        private double semanticSimilarityThreshold = 0.75;
        private int semanticTopK = 5;
    }

    @Data
    public static class RagProperties {
        private int chunkSize = 500;
        private int chunkOverlap = 50;
        private double hybridWeight = 0.7;
    }

    @Data
    public static class ToolProperties {
        private Duration mcpTimeout = Duration.ofSeconds(30);
        private boolean sandboxEnabled = false;
    }

    @Data
    public static class EvalProperties {
        private int concurrency = 4;
        private double passThreshold = 7.0;
    }
}
