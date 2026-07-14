package com.agentforge.service;

import com.agentforge.engine.agent.AgentContext;
import com.agentforge.engine.agent.AgentFactory;
import com.agentforge.engine.memory.MemoryManager;
import com.agentforge.sdk.EpisodicEntry;
import com.agentforge.observer.AgentObserver;
import com.agentforge.sdk.AgentResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * Agent 服务层 — 编排引擎、记忆、工具、观测的核心服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentService {

    private final AgentFactory agentFactory;
    private final MemoryManager memoryManager;
    private final AgentObserver observer;

    /**
     * 执行 Agent 任务
     *
     * @param agentType Agent 类型 (react / plan_execute / reflection)
     * @param input     用户输入
     * @param options   可选配置 (sessionId, systemPrompt, maxSteps)
     */
    public AgentResult execute(String agentType, String input, Map<String, Object> options) {
        String traceId = java.util.UUID.randomUUID().toString();
        var trace = observer.startTrace(traceId, agentType, input);

        String sessionId = (String) options.getOrDefault("sessionId", traceId);

        AgentContext context = AgentContext.builder()
                .executionId(sessionId)
                .traceId(traceId)
                .input(input)
                .systemPrompt((String) options.get("systemPrompt"))
                .memoryManager(memoryManager)
                .maxSteps((Integer) options.getOrDefault("maxSteps", 20))
                .build();

        // 注入相关历史记忆到 context
        List<EpisodicEntry> memories = memoryManager.searchEpisodic(input, 3);
        if (!memories.isEmpty()) {
            log.info("[AgentService] 检索到 {} 条相关历史记忆", memories.size());
            context.getVariables().put("relevantMemories", memories);
        }

        AgentResult result = agentFactory.getAgent(agentType).execute(context);

        // 持久化情节记忆
        memoryManager.storeEpisodic(EpisodicEntry.of(
                sessionId, agentType, input,
                result.output(), result.success(), result.latencyMs()));

        observer.endTrace(traceId, result);
        return result;
    }

    public List<String> getSupportedAgentTypes() {
        return agentFactory.getSupportedTypes();
    }
}
