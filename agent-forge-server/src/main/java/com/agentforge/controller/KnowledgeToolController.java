package com.agentforge.controller;

import org.springframework.context.annotation.Profile;

import com.agentforge.engine.knowledge.KnowledgeBase;
import com.agentforge.engine.knowledge.PgVectorKnowledgeBase;
import com.agentforge.engine.tool.ToolRegistrar;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 知识库 & 工具管理 API
 */
@Profile("!dev")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class KnowledgeToolController {

    private final PgVectorKnowledgeBase knowledgeBase;
    private final ToolRegistrar toolRegistrar;

    // ==================== 知识库 ====================

    @PostMapping("/knowledge/{name}/ingest")
    public Map<String, Object> ingestKnowledge(@PathVariable String name,
                                                @RequestBody Map<String, Object> body) {
        knowledgeBase.ingest((String) body.get("content"),
                Map.of("kb_name", name, "source", body.getOrDefault("source", "api")));
        return Map.of("success", true, "stats", knowledgeBase.getStats());
    }

    @GetMapping("/knowledge/{name}/search")
    public Map<String, Object> searchKnowledge(@PathVariable String name,
                                                @RequestParam String query,
                                                @RequestParam(defaultValue = "5") int topK,
                                                @RequestParam(defaultValue = "0.7") double threshold) {
        var results = knowledgeBase.search(query, topK, threshold);
        return Map.of("success", true, "results", results, "count", results.size());
    }

    @GetMapping("/knowledge")
    public Map<String, Object> listKnowledgeBases() {
        return Map.of("stats", knowledgeBase.getStats());
    }

    // ==================== 工具管理 ====================

    @GetMapping("/tools")
    public Map<String, Object> listTools() {
        Map<String, Object> tools = new java.util.LinkedHashMap<>();
        toolRegistrar.getDefinitions().forEach((name, def) -> tools.put(name, Map.of(
                "name", def.name(),
                "description", def.description(),
                "schema", def.inputSchema()
        )));
        return Map.of("tools", tools, "count", tools.size());
    }
}
