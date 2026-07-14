package com.agentforge.observer;

import com.agentforge.sdk.AgentResult;
import com.agentforge.sdk.AgentStepRecord;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.trace.*;
import io.opentelemetry.context.Scope;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 真正的 OpenTelemetry 全链路观测
 * <p>
 * 为每次 Agent 执行创建 Span，记录完整调用链：
 * - Agent 执行 → root Span
 * - 每个 tool call → 子 Span
 * - 每个 LLM 调用 → 子 Span
 * <p>
 * 与旧版 AtomicLong 计数器的区别：
 * 旧版：纯内存计数器，无追踪上下文，无导出
 * 新版：真实 Span → OTLP 导出 → Jaeger UI 可视化
 */
@Slf4j
@Component
public class AgentObserver {

    private final Tracer tracer;
    private final Map<String, Span> activeSpans = new ConcurrentHashMap<>();
    private final AtomicLong totalExecutions = new AtomicLong(0);
    private final AtomicLong successExecutions = new AtomicLong(0);

    public AgentObserver(OpenTelemetry openTelemetry) {
        this.tracer = openTelemetry.getTracer("agentforge.agent", "1.0.0");
        log.info("[Observer] OpenTelemetry Tracer 初始化: agentforge.agent v1.0.0");
    }

    @PostConstruct
    public void init() {
        log.info("[Observer] 就绪 — Span 将导出到 OTLP Collector (localhost:4317) -> Jaeger (localhost:16686)");
    }

    @PreDestroy
    public void shutdown() {}

    // ==================== 追踪 ====================

    public Span startTrace(String traceId, String agentType, String input) {
        Span span = tracer.spanBuilder("agent.execute")
                .setSpanKind(SpanKind.SERVER)
                .setAttribute("agent.type", agentType)
                .setAttribute("input.length", String.valueOf(input != null ? input.length() : 0))
                .setAttribute("trace.id", traceId)
                .startSpan();

        activeSpans.put(traceId, span);
        log.debug("[Observer] Span 开始: traceId={}, agentType={}", traceId, agentType);
        return span;
    }

    public Span createToolSpan(String traceId, String toolName) {
        Span parentSpan = activeSpans.get(traceId);
        if (parentSpan == null) return Span.getInvalid();

        return tracer.spanBuilder("tool.execute." + toolName)
                .setParent(io.opentelemetry.context.Context.current().with(parentSpan))
                .setSpanKind(SpanKind.CLIENT)
                .setAttribute("tool.name", toolName)
                .startSpan();
    }

    public void recordStep(String traceId, AgentStepRecord step) {
        Span span = activeSpans.get(traceId);
        if (span == null) return;

        span.addEvent("agent.step", Attributes.builder()
                .put("step.index", step.stepIndex())
                .put("step.type", step.stepType().name())
                .put("step.status", step.status())
                .put("step.latency_ms", step.latencyMs())
                .build());
    }

    public void endTrace(String traceId, AgentResult result) {
        Span span = activeSpans.remove(traceId);
        if (span == null) return;

        span.setAttribute("agent.success", result.success());
        span.setAttribute("agent.latency_ms", result.latencyMs());
        span.setAttribute("agent.steps", result.steps() != null ? result.steps().size() : 0);
        span.setAttribute("agent.tokens_total", result.tokenUsage() != null ? result.tokenUsage().totalTokens() : 0);

        if (!result.success()) {
            span.setStatus(StatusCode.ERROR, result.errorMessage() != null ? result.errorMessage() : "unknown error");
            span.recordException(new RuntimeException(result.errorMessage()));
        } else {
            span.setStatus(StatusCode.OK);
        }

        span.end();

        totalExecutions.incrementAndGet();
        if (result.success()) successExecutions.incrementAndGet();

        log.info("[Observer] Span 结束: traceId={}, success={}, latency={}ms, steps={}",
                traceId, result.success(), result.latencyMs(),
                result.steps() != null ? result.steps().size() : 0);
    }

    // ==================== 指标快照 ====================

    public ObserverSnapshot getMetrics() {
        return new ObserverSnapshot(
                totalExecutions.get(), successExecutions.get(),
                totalExecutions.get() > 0 ? (double) successExecutions.get() / totalExecutions.get() * 100 : 0,
                0, 0,  // tokens/latency 需要从 Span 聚合，此处通过 Jaeger 查询
                Map.of()
        );
    }

    public record ObserverSnapshot(
            long totalExecutions, long successExecutions,
            double successRate, long totalTokens, long avgLatencyMs,
            Map<String, ?> metricsByType
    ) {}
}
