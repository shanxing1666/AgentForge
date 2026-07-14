package com.agentforge.engine.orchestrator;

import com.agentforge.engine.agent.AgentContext;
import com.agentforge.engine.agent.AgentFactory;
import com.agentforge.sdk.AgentResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;

/**
 * 多智能体编排器
 * <p>
 * 协调多个 Agent 并行或串行处理复杂任务的子任务。
 * 使用 Virtual Threads 实现高并发执行。
 */
@Slf4j
@Component
public class MultiAgentOrchestrator {

    private final AgentFactory agentFactory;

    public MultiAgentOrchestrator(AgentFactory agentFactory) {
        this.agentFactory = agentFactory;
    }

    /**
     * 多 Agent 并行分析：将任务拆解为子任务，并行分派给 Agent
     */
    public OrchestrationResult orchestrate(String task, List<String> subTasks) {
        String orchestrationId = UUID.randomUUID().toString();
        long startTime = System.currentTimeMillis();
        log.info("[Orchestrator] 开始编排: id={}, subTasks={}", orchestrationId, subTasks.size());

        List<CompletableFuture<AgentResult>> futures = new ArrayList<>();
        for (int i = 0; i < subTasks.size(); i++) {
            String subTask = subTasks.get(i);
            int idx = i;
            futures.add(CompletableFuture.supplyAsync(() -> {
                AgentContext ctx = AgentContext.builder()
                        .executionId(orchestrationId + "-sub-" + idx)
                        .input(subTask)
                        .maxSteps(10)
                        .build();
                return agentFactory.getReactAgent().execute(ctx);
            }, Executors.newVirtualThreadPerTaskExecutor()));
        }

        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();
        List<AgentResult> subResults = futures.stream().map(CompletableFuture::join).toList();

        // 汇总
        StringBuilder synthesis = new StringBuilder("【多Agent并行分析结果】\n\n");
        for (int i = 0; i < subResults.size(); i++) {
            synthesis.append("### 维度").append(i + 1).append(": ").append(subTasks.get(i)).append("\n");
            synthesis.append(subResults.get(i).output()).append("\n\n");
        }

        long latency = System.currentTimeMillis() - startTime;
        log.info("[Orchestrator] 编排完成: id={}, latency={}ms", orchestrationId, latency);
        return new OrchestrationResult(true, synthesis.toString(), subResults, subTasks, latency);
    }

    public record OrchestrationResult(
            boolean success, String output,
            List<AgentResult> subResults, List<String> subTasks,
            long latencyMs
    ) {}
}
