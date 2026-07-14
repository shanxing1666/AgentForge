package com.agentforge.controller;

import com.agentforge.engine.orchestrator.MultiAgentOrchestrator;
import com.agentforge.engine.tool.ToolRegistrar;
import com.agentforge.observer.AgentObserver;
import com.agentforge.service.AgentService;
import com.agentforge.sdk.AgentResult;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Agent API 控制器
 */
@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
public class AgentController {

    private final AgentService agentService;
    private final AgentObserver observer;
    private final MultiAgentOrchestrator orchestrator;
    private final ToolRegistrar toolRegistrar;

    @PostMapping("/execute")
    public Map<String, Object> execute(@RequestBody Map<String, Object> request) {
        String agentType = (String) request.getOrDefault("agentType", "react");
        String input = (String) request.get("input");
        @SuppressWarnings("unchecked")
        Map<String, Object> options = (Map<String, Object>) request.getOrDefault("options", Map.of());

        if (input == null || input.isBlank()) {
            return Map.of("success", false, "error", "input 不能为空");
        }

        AgentResult result = agentService.execute(agentType, input, options);
        return Map.of(
                "success", result.success(),
                "output", result.output(),
                "traceId", result.traceId(),
                "latencyMs", result.latencyMs(),
                "steps", result.steps().stream().map(s -> Map.of(
                        "index", s.stepIndex(),
                        "type", s.stepType().name(),
                        "status", s.status(),
                        "latencyMs", s.latencyMs()
                )).toList()
        );
    }

    @GetMapping(value = "/execute/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<Map<String, Object>> executeStream(@RequestParam String agentType, @RequestParam String input) {
        String traceId = java.util.UUID.randomUUID().toString();
        return Flux.create(sink -> {
            Thread.ofVirtual().start(() -> {
                try {
                    sink.next(Map.of("type", "start", "traceId", traceId));
                    AgentResult result = agentService.execute(agentType, input, Map.of());
                    result.steps().forEach(step -> sink.next(Map.of("type", "step", "index", step.stepIndex())));
                    sink.next(Map.of("type", "complete", "success", result.success(), "output", result.output()));
                    sink.complete();
                } catch (Exception e) {
                    sink.next(Map.of("type", "error", "message", e.getMessage()));
                    sink.complete();
                }
            });
        });
    }

    @PostMapping("/orchestrate")
    public Map<String, Object> orchestrate(@RequestBody Map<String, Object> request) {
        String task = (String) request.get("task");
        @SuppressWarnings("unchecked")
        List<String> subTasks = (List<String>) request.getOrDefault("subTasks", List.of("分析维度一", "分析维度二"));

        var result = orchestrator.orchestrate(task, subTasks);
        return Map.of("success", result.success(), "output", result.output(),
                "subTasks", result.subTasks(), "latencyMs", result.latencyMs());
    }

    @GetMapping("/types")
    public Map<String, Object> getTypes() {
        return Map.of("types", agentService.getSupportedAgentTypes());
    }

    @GetMapping("/metrics")
    public AgentObserver.ObserverSnapshot getMetrics() {
        return observer.getMetrics();
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of("status", "UP", "timestamp", System.currentTimeMillis());
    }

    @GetMapping("/tools")
    public Map<String, Object> getTools() {
        Map<String, Object> tools = new LinkedHashMap<>();
        toolRegistrar.getDefinitions().forEach((name, def) -> tools.put(name, Map.of(
                "name", def.name(), "description", def.description().length() > 80
                        ? def.description().substring(0, 80) + "..." : def.description()
        )));
        return Map.of("tools", tools, "count", tools.size());
    }
}

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
class ToolsController {
    private final ToolRegistrar toolRegistrar;
    @GetMapping("/tools") Map<String, Object> list() {
        Map<String, Object> tools = new LinkedHashMap<>();
        toolRegistrar.getDefinitions().forEach((name, def) -> tools.put(name, Map.of(
                "name", def.name(), "description", def.description()
        )));
        return Map.of("tools", tools, "count", tools.size());
    }
}
