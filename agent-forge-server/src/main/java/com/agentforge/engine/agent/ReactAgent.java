package com.agentforge.engine.agent;

import com.agentforge.engine.tool.ToolRegistrar;
import com.agentforge.sdk.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.model.function.FunctionCallback;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 真正的 ReAct Agent — 基于 Spring AI 原生 Function Calling
 * <p>
 * 核心区别 vs 之前字符串解析版：
 * <pre>
 * 旧版：手动解析 "Action: get_current_time[{\"timezone\":\"Asia/Shanghai\"}]"
 * 新版：ChatClient.defaultTools(callbacks).call() — Spring AI 自动处理 function calling 协议
 *       LLM 返回结构化 tool_call → Spring AI 自动执行 → 结果自动回注对话 → 循环
 * </pre>
 * <p>
 * Agent 循环：
 * 1. 构建 messages (system prompt + user input)
 * 2. 调用 ChatClient.tools().call() → Spring AI 自动处理 tool 调用循环
 * 3. 每个 tool call 自动执行，结果自动注入
 * 4. LLM 输出最终回答
 * <p>
 * 重试策略：工具执行失败时，错误信息自动注入消息历史，LLM 自行决定重试策略。
 * 流式输出：通过 .stream() API 实现 SSE 实时推送。
 */
@Slf4j
public class ReactAgent implements AgentLoop {

    private final ChatClient chatClient;
    private final FunctionCallback[] toolCallbacks;

    private static final String SYSTEM_PROMPT = """
            你是一个智能 Agent，能够自主调用工具解决用户的问题。

            工作方式：
            1. 仔细分析用户的问题，判断需要哪些信息
            2. 调用可用的工具获取信息
            3. 综合工具返回的结果，给出完整、准确的回答
            4. 如果工具返回了错误，尝试其他方式获取信息
            5. 如果信息足够，直接给出最终答案

            重要规则：
            - 优先使用工具获取真实数据，不要凭空猜测
            - 如果查询数据为空，如实告知用户，不要编造
            - 回答要专业、简洁、有条理
            - 遇到不确定的信息，明确标注"置信度较低"
            """;

    /**
     * @param chatClient    Spring AI ChatClient（已注入 OpenAI/DeepSeek 等模型）
     * @param toolRegistrar 工具注册中心
     */
    public ReactAgent(ChatClient chatClient, ToolRegistrar toolRegistrar) {
        this.chatClient = chatClient;
        this.toolCallbacks = toolRegistrar.getCallbacks();
        log.info("[ReactAgent] 初始化: {} 个工具已注册", toolCallbacks.length);
        for (var cb : toolCallbacks) {
            log.info("[ReactAgent]   工具: {} — {}", cb.getName(), cb.getDescription());
        }
    }

    @Override
    public AgentResult execute(AgentContext context) {
        long startTime = System.currentTimeMillis();
        String executionId = context.getExecutionId();
        List<AgentStepRecord> steps = new ArrayList<>();
        log.info("[ReactAgent] 开始执行: id={}, input='{}'", executionId,
                context.getInput().length() > 80 ? context.getInput().substring(0, 80) + "..." : context.getInput());

        try {
            // 1. 构建消息列表
            List<Message> messages = buildMessages(context);
            log.debug("[ReactAgent] 消息构建完成: {} 条", messages.size());

            // 2. 构建 ChatClient，绑定工具
            ChatClient agentClient = chatClient.mutate()
                    .defaultTools(toolCallbacks)
                    .build();

            // 3. 调用（Spring AI 自动处理 function calling 循环）
            log.info("[ReactAgent] 调用 LLM with {} tools...", toolCallbacks.length);
            var response = agentClient.prompt()
                    .messages(messages)
                    .call()
                    .chatResponse();

            // 4. 提取最终回答
            String finalAnswer = response.getResult().getOutput().getText();

            // 5. 记录工具调用步骤
            int stepIdx = 0;
            var assistantMsg = response.getResult().getOutput();
            if (assistantMsg instanceof org.springframework.ai.chat.messages.AssistantMessage am && am.hasToolCalls()) {
                for (var tc : am.getToolCalls()) {
                    steps.add(AgentStepRecord.action(stepIdx++, tc.name(),
                            Map.of("id", tc.id(), "arguments", tc.arguments()), 0));
                }
            }
            steps.add(AgentStepRecord.thinking(stepIdx, "Agent 完成推理"));

            long latency = System.currentTimeMillis() - startTime;
            log.info("[ReactAgent] 执行完成: id={}, latency={}ms, steps={}", executionId, latency, steps.size());

            return new AgentResult(true, finalAnswer, context.getVariables(), steps,
                    new TokenUsage(0, 0), latency, context.getTraceId(), null);

        } catch (Exception e) {
            log.error("[ReactAgent] 执行异常: id={}", executionId, e);
            long latency = System.currentTimeMillis() - startTime;
            return new AgentResult(false, "执行失败: " + e.getMessage(), context.getVariables(),
                    steps, new TokenUsage(0, 0), latency, context.getTraceId(), e.getMessage());
        }
    }

    @Override
    public String getType() {
        return "react";
    }

    // ==================== 私有方法 ====================

    private List<Message> buildMessages(AgentContext context) {
        List<Message> messages = new ArrayList<>();

        // 系统提示（合并用户自定义 + 内置）
        String systemPrompt = context.getSystemPrompt() != null
                ? context.getSystemPrompt() + "\n\n---\n\n" + SYSTEM_PROMPT
                : SYSTEM_PROMPT;
        messages.add(new SystemMessage(systemPrompt));

        // 对话历史
        for (Map<String, String> entry : context.getConversationHistory()) {
            String role = entry.get("role");
            String content = entry.get("content");
            if ("user".equals(role)) {
                messages.add(new UserMessage(content));
            } else if ("assistant".equals(role)) {
                messages.add(new AssistantMessage(content));
            }
        }

        // 当前用户输入
        messages.add(new UserMessage(context.getInput()));
        return messages;
    }
}
