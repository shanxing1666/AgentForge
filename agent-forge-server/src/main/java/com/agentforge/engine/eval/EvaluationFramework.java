package com.agentforge.engine.eval;

import com.agentforge.engine.agent.AgentContext;
import com.agentforge.engine.agent.AgentFactory;
import com.agentforge.sdk.AgentResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Agent 评测框架
 * <p>
 * 支持回测数据集评测和 A/B 对照实验。
 * 通过并发执行测试用例，收集准确率、效率、稳定性等多维指标。
 */
@Slf4j
@Component
public class EvaluationFramework {

    private final AgentFactory agentFactory;

    public EvaluationFramework(AgentFactory agentFactory) {
        this.agentFactory = agentFactory;
    }

    public EvaluationReport runEvaluation(List<EvalCase> dataset, int concurrency) {
        long startTime = System.currentTimeMillis();
        log.info("[Eval] 开始: {} cases, concurrency={}", dataset.size(), concurrency);

        AtomicInteger passCount = new AtomicInteger(0);
        List<EvalCaseResult> caseResults = new CopyOnWriteArrayList<>();
        Semaphore semaphore = new Semaphore(concurrency);
        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (EvalCase tc : dataset) {
            futures.add(CompletableFuture.runAsync(() -> {
                try { semaphore.acquire(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); return; }
                try {
                    AgentContext ctx = AgentContext.builder().input(tc.input).maxSteps(15).build();
                    AgentResult result = agentFactory.getReactAgent().execute(ctx);
                    boolean pass = result.success() && result.output() != null && !result.output().isBlank();
                    if (pass) passCount.incrementAndGet();
                    caseResults.add(new EvalCaseResult(tc.input, result.output(), pass, result.latencyMs()));
                } finally { semaphore.release(); }
            }, Executors.newVirtualThreadPerTaskExecutor()));
        }
        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();

        double accuracy = (double) passCount.get() / Math.max(dataset.size(), 1) * 100;
        long avgLatency = caseResults.stream().mapToLong(EvalCaseResult::latencyMs).sum() / Math.max(caseResults.size(), 1);

        EvaluationReport report = new EvaluationReport(dataset.size(), passCount.get(), dataset.size() - passCount.get(),
                accuracy, avgLatency, caseResults, System.currentTimeMillis() - startTime, accuracy >= 70);
        log.info("[Eval] 完成: pass={}/{}, accuracy={:.1f}%", passCount.get(), dataset.size(), accuracy);
        return report;
    }

    public record EvalCase(String input) {}
    public record EvalCaseResult(String input, String output, boolean pass, long latencyMs) {}
    public record EvaluationReport(int total, int passed, int failed, double accuracy,
                                    long avgLatencyMs, List<EvalCaseResult> results,
                                    long totalLatencyMs, boolean passed_) {}
}
