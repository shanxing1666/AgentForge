package com.agentforge;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * AgentForge — 企业级 AI Agent 开发与运营平台
 * <p>
 * 核心能力：自主 Agent 引擎 | 三层记忆体系 | RAG 知识库 |
 * MCP 工具编排 | 多智能体协作 | 全链路可观测 | 自动化评测
 */
@SpringBootApplication
@EnableAsync
@ConfigurationPropertiesScan
public class AgentForgeApplication {

    public static void main(String[] args) {
        SpringApplication.run(AgentForgeApplication.class, args);
    }
}
