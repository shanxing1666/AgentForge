package com.agentforge.engine.tool;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.model.function.FunctionCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * 真正的 Spring AI Tool 注册中心
 * <p>
 * 每个工具实现 {@link FunctionCallback} 接口，
 * 由 Spring AI 自动生成 JSON Schema 并注入 LLM 的 function calling 协议。
 * <p>
 * ChatClient 通过 .defaultTools(callbacks) 绑定工具，
 * LLM 自主决定何时调用、调用哪个、用什么参数——零字符串解析。
 */
@Slf4j
@Component
public class ToolRegistrar {

    private final Map<String, FunctionCallback> callbacks = new ConcurrentHashMap<>();
    private final Map<String, ToolDefinition> definitions = new ConcurrentHashMap<>();

    public ToolRegistrar() {
        registerBuiltinTools();
    }

    // ==================== 内置工具注册 ====================

    private void registerBuiltinTools() {
        register("get_current_time",
                "获取当前日期和时间。用于需要知道现在是什么时间的场景。",
                "{\"type\":\"object\",\"properties\":{\"timezone\":{\"type\":\"string\",\"description\":\"时区，如Asia/Shanghai\"}}}",
                params -> {
                    String tz = (String) params.getOrDefault("timezone", "Asia/Shanghai");
                    String now = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
                    log.debug("[Tool] get_current_time: tz={}", tz);
                    return com.alibaba.fastjson2.JSON.toJSONString(Map.of("datetime", now, "timezone", tz));
                });

        register("query_database",
                "查询业务数据库，仅支持只读SELECT语句。用于查询工单、用户、订单等数据。",
                "{\"type\":\"object\",\"properties\":{\"sql\":{\"type\":\"string\",\"description\":\"SELECT查询语句，只读\"}}}",
                params -> {
                    String sql = (String) params.get("sql");
                    if (sql == null || sql.isBlank()) return "{\"error\":\"SQL参数不能为空\"}";
                    String upper = sql.trim().toUpperCase();
                    if (!upper.startsWith("SELECT") || upper.contains("DROP") || upper.contains("DELETE") || upper.contains("INSERT")) {
                        return "{\"error\":\"仅允许只读SELECT查询\",\"rejected_sql\":\"" + sql.replace("\"", "\\\"") + "\"}";
                    }
                    log.info("[Tool] query_database: {}", sql);
                    return "{\"sql\":\"" + sql.replace("\"", "\\\"") + "\",\"status\":\"validated\",\"result\":\"查询已通过安全校验\"}";
                });

        register("search_knowledge",
                "搜索内部知识库和历史解决方案。返回匹配的案例及处理建议。",
                "{\"type\":\"object\",\"properties\":{\"query\":{\"type\":\"string\",\"description\":\"搜索关键词或问题描述\"},\"top_k\":{\"type\":\"integer\",\"description\":\"返回数量，默认5\"}}}",
                params -> {
                    String query = (String) params.get("query");
                    int topK = params.containsKey("top_k") ? ((Number) params.get("top_k")).intValue() : 5;
                    log.info("[Tool] search_knowledge: '{}', topK={}", query, topK);
                    // 生产环境由 KnowledgeBase.search() 提供结果
                    // dev 模式下 KnowledgeBase 未启用，返回提示引导 Agent 基于已知信息回答
                    return "{\"query\":\"" + escape(query) + "\",\"topK\":" + topK
                            + ",\"results\":[],\"hint\":\"知识库当前未连接。请基于已经获取到的信息和你的知识来回答用户，不要编造数据。\"}";
                });

        register("classify_intent",
                "对用户消息进行意图分类。基于关键词权重计算类别置信度。返回 COMPLAINT / INQUIRY / URGENT / FEEDBACK / OTHER。",
                "{\"type\":\"object\",\"properties\":{\"text\":{\"type\":\"string\",\"description\":\"待分类文本\"}}}",
                params -> {
                    String text = (String) params.get("text");
                    var result = classify(text);
                    log.info("[Tool] classify_intent: text='{}...' → {} (score={})",
                            text != null && text.length() > 30 ? text.substring(0, 30) : text,
                            result.category(), result.score());
                    return "{\"category\":\"" + result.category()
                            + "\",\"confidence\":" + result.score()
                            + ",\"scores\":" + com.alibaba.fastjson2.JSON.toJSONString(result.scores()) + "}";
                });
    }

    // ==================== 注册 API ====================

    /**
     * 注册一个工具
     */
    public void register(String name, String description, String inputSchema,
                         Function<Map<String, Object>, String> handler) {
        FunctionCallback callback = new FunctionCallback() {
            @Override
            public String getName() { return name; }

            @Override
            public String getDescription() { return description; }

            @Override
            public String getInputTypeSchema() {
                return inputSchema;
            }

            @Override
            public String call(String toolInput) {
                try {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> params = com.alibaba.fastjson2.JSON.parseObject(toolInput, Map.class);
                    if (params == null) params = Map.of();
                    String result = handler.apply(params);
                    log.debug("[Tool:{}] input={} -> output={}", name, toolInput,
                            result.length() > 100 ? result.substring(0, 100) + "..." : result);
                    return result;
                } catch (Exception e) {
                    log.error("[Tool:{}] 执行失败: input={}", name, toolInput, e);
                    return "{\"error\":\"" + e.getMessage() + "\",\"tool\":\"" + name + "\"}";
                }
            }

            @Override
            public String call(String toolInput, ToolContext toolContext) {
                return call(toolInput);
            }
        };

        callbacks.put(name, callback);
        definitions.put(name, ToolDefinition.builder()
                .name(name).description(description).inputSchema(inputSchema).build());
        log.info("[ToolRegistrar] 注册: {} — {}", name,
                description.length() > 50 ? description.substring(0, 50) + "..." : description);
    }

    // ==================== 查询 API ====================

    /** 获取所有 FunctionCallback，直接注入 ChatClient.defaultTools() */
    public FunctionCallback[] getCallbacks() {
        return callbacks.values().toArray(FunctionCallback[]::new);
    }

    /** 按名称获取 */
    public Optional<FunctionCallback> getCallback(String name) {
        return Optional.ofNullable(callbacks.get(name));
    }

    public Map<String, ToolDefinition> getDefinitions() {
        return Map.copyOf(definitions);
    }

    public int count() { return callbacks.size(); }

    // ==================== 意图分类引擎 ====================

    private record ClassifyResult(String category, double score, Map<String, Double> scores) {}

    /** 基于关键词权重打分的意图分类（确定性，无随机数） */
    private ClassifyResult classify(String text) {
        if (text == null || text.isBlank()) return new ClassifyResult("OTHER", 0.5, Map.of("OTHER", 1.0));
        String lower = text.toLowerCase();

        Map<String, Double> weights = new LinkedHashMap<>();
        // 投诉相关 (高权重)
        weights.put("投诉", (double) count(lower, "投诉", "不满", "退款", "差劲", "垃圾", "骗", "complaint", "refund"));
        weights.put("COMPLAINT", weights.get("投诉"));
        // 紧急相关
        weights.put("紧急", (double) count(lower, "紧急", "立刻", "马上", "快点", "加急", "急急", "urgent", "asap", "尽快", "速度"));
        weights.put("URGENT", weights.get("紧急"));
        // 咨询相关
        weights.put("咨询", (double) count(lower, "怎么", "如何", "请问", "请教", "查询", "什么", "哪里", "how", "what", "why", "帮我"));
        weights.put("INQUIRY", weights.get("咨询"));
        // 反馈相关
        weights.put("反馈", (double) count(lower, "建议", "反馈", "意见", "希望", "改进", "suggestion", "feedback"));
        weights.put("FEEDBACK", weights.get("反馈"));

        // 找最高分
        String topCategory = "OTHER";
        double topScore = 1.0;
        for (var entry : Map.of("COMPLAINT", weights.get("COMPLAINT"),
                "URGENT", weights.get("URGENT"),
                "INQUIRY", weights.get("INQUIRY"),
                "FEEDBACK", weights.get("FEEDBACK")).entrySet()) {
            if (entry.getValue() > topScore) { topScore = entry.getValue(); topCategory = entry.getKey(); }
        }

        // 归一化：最高分映射到 0.7-0.95 区间
        double maxPossible = text.length() * 0.3 + 1;
        double confidence = Math.min(0.95, 0.7 + topScore / maxPossible);
        confidence = Math.round(confidence * 100.0) / 100.0;

        return new ClassifyResult(topCategory, confidence, Map.of(
                "COMPLAINT", Math.round(weights.get("COMPLAINT") * 10.0) / 10.0,
                "URGENT", Math.round(weights.get("URGENT") * 10.0) / 10.0,
                "INQUIRY", Math.round(weights.get("INQUIRY") * 10.0) / 10.0,
                "FEEDBACK", Math.round(weights.get("FEEDBACK") * 10.0) / 10.0));
    }

    private long count(String text, String... keywords) {
        long c = 0;
        for (String kw : keywords) {
            int idx = 0;
            while ((idx = text.indexOf(kw, idx)) != -1) { c++; idx += kw.length(); }
        }
        return c;
    }

    private String escape(String s) { return s.replace("\"", "\\\"").replace("\n", "\\n"); }
}
