package com.agentforge.service;

import org.springframework.context.annotation.Profile;

import com.agentforge.engine.agent.AgentContext;
import com.agentforge.engine.agent.AgentFactory;
import com.agentforge.engine.knowledge.PgVectorKnowledgeBase;
import com.agentforge.engine.tool.ToolRegistrar;
import com.agentforge.sdk.AgentResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 智能客服工单分析 — 真实业务 Agent
 * <p>
 * 场景：客服团队每天收到大量工单，需要快速判断紧急程度、
 * 查找历史相似案例、给出处理建议。
 * <p>
 * Agent 的完整思考链路：
 * 1. classify_intent → 判断工单类型（投诉/咨询/紧急/反馈）
 * 2. search_knowledge → 在历史方案库中检索相似案例
 * 3. query_database → 查 SLA 状态、客户信息
 * 4. 综合输出：工单分类 + 历史方案 + 处理建议 + 预计SLA
 * <p>
 * 这是demo展示agent真正"落地"价值的模块——不是通用agent平台，
 * 而是解决具体业务问题。
 */
@Slf4j
@Profile("!dev")
@Service
public class TicketAnalysisService {

    private final AgentFactory agentFactory;
    private final PgVectorKnowledgeBase knowledgeBase;
    private final ToolRegistrar toolRegistrar;

    // 模拟历史方案库（生产环境从数据库/向量库加载）
    private static final String SAMPLE_TICKETS = """
            【案例1】用户投诉订单延迟 → 处理方案：优先退款+补偿优惠券，SLA 2小时
            【案例2】用户咨询退款流程 → 处理方案：引导至自助退款页面，告知3-5个工作日到账
            【案例3】VIP用户紧急投诉 → 处理方案：升级至高级客服，电话回访，24小时内解决
            【案例4】用户反馈App闪退 → 处理方案：收集设备信息+日志，转技术团队排查
            【案例5】用户咨询会员权益 → 处理方案：发送会员权益详解文档，引导查看FAQ
            """;

    public TicketAnalysisService(AgentFactory agentFactory,
                                  PgVectorKnowledgeBase knowledgeBase,
                                  ToolRegistrar toolRegistrar) {
        this.agentFactory = agentFactory;
        this.knowledgeBase = knowledgeBase;
        this.toolRegistrar = toolRegistrar;

        // 异步初始化知识库（避免因API Key缺失阻断启动）
        Thread.ofVirtual().start(() -> {
            try {
                Thread.sleep(1000); // 等EmbeddingModel就绪
                initKnowledgeBase();
            } catch (Exception e) {
                log.warn("[TicketAnalysis] 知识库初始化跳过(API Key未配置?): {}", e.getMessage());
            }
        });
    }

    private void initKnowledgeBase() {
        log.info("[TicketAnalysis] 加载历史工单方案到知识库...");
        knowledgeBase.ingest(SAMPLE_TICKETS,
                Map.of("kb_name", "ticket_solutions", "source", "historical_tickets"));
        log.info("[TicketAnalysis] 知识库就绪: {}", knowledgeBase.getStats());
    }

    /**
     * 分析客服工单
     *
     * @param ticketContent 工单内容
     * @param customerLevel 客户等级 (normal / vip)
     * @param slaHours      距离SLA截止的小时数
     * @return 分析结果
     */
    public TicketAnalysisResult analyze(String ticketContent, String customerLevel, int slaHours) {
        log.info("[TicketAnalysis] 收到工单: level={}, slaHours={}, content='{}...'",
                customerLevel, slaHours,
                ticketContent.length() > 60 ? ticketContent.substring(0, 60) : ticketContent);

        // 1. 检索相似历史案例
        var retrievalStart = System.currentTimeMillis();
        List<com.agentforge.engine.knowledge.KnowledgeChunk> similarCases =
                knowledgeBase.search(ticketContent, 3, 0.7);
        long retrievalMs = System.currentTimeMillis() - retrievalStart;
        log.info("[TicketAnalysis] 检索到 {} 条相似案例 ({}ms)", similarCases.size(), retrievalMs);

        // 2. 构建增强输入
        StringBuilder enhancedInput = new StringBuilder();
        enhancedInput.append("【工单内容】\n").append(ticketContent).append("\n\n");
        enhancedInput.append("【客户信息】\n");
        enhancedInput.append("- 客户等级: ").append(customerLevel).append("\n");
        enhancedInput.append("- 距离SLA截止: ").append(slaHours).append("小时\n");

        if (!similarCases.isEmpty()) {
            enhancedInput.append("\n【历史相似案例】（来自知识库检索）\n");
            for (int i = 0; i < similarCases.size(); i++) {
                enhancedInput.append("---\n");
                enhancedInput.append(similarCases.get(i).content()).append("\n");
                enhancedInput.append("(相关度: ").append(String.format("%.0f%%",
                        similarCases.get(i).relevanceScore() * 100)).append(")\n");
            }
        }

        enhancedInput.append("\n请分析以上工单，输出：\n");
        enhancedInput.append("1. 意图分类（使用 classify_intent 工具）\n");
        enhancedInput.append("2. 紧急程度评估\n");
        enhancedInput.append("3. 推荐处理方案（参考历史案例）\n");
        enhancedInput.append("4. 预计处理时间\n");
        enhancedInput.append("5. 是否需要升级处理");

        // 3. Agent 执行
        AgentContext context = AgentContext.builder()
                .input(enhancedInput.toString())
                .systemPrompt("""
                        你是一个资深的客服工单分析专家，有10年客服管理经验。
                        请认真分析每一个工单，给出专业、可执行的建议。
                        对于VIP客户和即将超时的工单，优先标记为紧急处理。
                        参考历史案例时要标注来源，不要凭空编造方案。
                        如果缺少关键信息，主动说明需要补充什么。
                        """)
                .maxSteps(15)
                .build();

        AgentResult result = agentFactory.getReactAgent().execute(context);

        return new TicketAnalysisResult(
                result.success(),
                result.output(),
                similarCases.size(),
                retrievalMs,
                result.latencyMs()
        );
    }

    public record TicketAnalysisResult(
            boolean success,
            String analysis,
            int similarCasesFound,
            long retrievalLatencyMs,
            long totalLatencyMs
    ) {}
}
