package com.agentforge.controller;

import com.agentforge.engine.eval.EvaluationFramework;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/eval")
@RequiredArgsConstructor
public class EvaluationController {

    private final EvaluationFramework evalFramework;

    @PostMapping("/run")
    public EvaluationFramework.EvaluationReport runEval(@RequestBody Map<String, Object> request) {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> cases = (List<Map<String, Object>>) request.get("dataset");
        int concurrency = (Integer) request.getOrDefault("concurrency", 4);

        List<EvaluationFramework.EvalCase> dataset = cases.stream()
                .map(c -> new EvaluationFramework.EvalCase((String) c.get("input")))
                .toList();

        return evalFramework.runEvaluation(dataset, concurrency);
    }
}
