package com.agentforge.controller;

import org.springframework.context.annotation.Profile;

import com.agentforge.service.TicketAnalysisService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 智能客服工单分析 API — 真实业务场景入口
 */
@Profile("!dev")
@RestController
@RequestMapping("/api/ticket")
@RequiredArgsConstructor
public class TicketAnalysisController {

    private final TicketAnalysisService ticketService;

    @PostMapping("/analyze")
    public Map<String, Object> analyze(@RequestBody Map<String, Object> request) {
        String content = (String) request.get("content");
        String customerLevel = (String) request.getOrDefault("customerLevel", "normal");
        int slaHours = (Integer) request.getOrDefault("slaHours", 24);

        TicketAnalysisService.TicketAnalysisResult result =
                ticketService.analyze(content, customerLevel, slaHours);

        return Map.of(
                "success", result.success(),
                "analysis", result.analysis(),
                "similarCasesFound", result.similarCasesFound(),
                "retrievalLatencyMs", result.retrievalLatencyMs(),
                "totalLatencyMs", result.totalLatencyMs()
        );
    }
}
