package com.agentforge.engine.memory;

import com.agentforge.sdk.EpisodicEntry;
import com.agentforge.sdk.SemanticEntry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dev模式记忆管理器 — 纯内存，EmbeddingModel可用时做真实语义检索
 */
@Slf4j
@Profile("dev")
@Component
public class DevMemoryManager implements MemoryManager {

    private final EmbeddingModel embeddingModel;
    private final Map<String, Map<String, Object>> working = new ConcurrentHashMap<>();
    private final Map<String, List<EpisodicEntry>> episodic = new ConcurrentHashMap<>();
    private final List<SemanticEntry> semantic = new ArrayList<>();

    public DevMemoryManager(EmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
        log.info("[Memory] Dev模式: EmbeddingModel {}", embeddingModel != null ? "已注入" : "未注入");
    }

    @Override public void storeWorking(String sId, String key, Object val) { working.computeIfAbsent(sId, k -> new HashMap<>()).put(key, val); }
    @Override public Optional<Object> getWorking(String sId, String key) { return Optional.ofNullable(working.getOrDefault(sId, Map.of()).get(key)); }
    @Override public void storeEpisodic(EpisodicEntry e) { episodic.computeIfAbsent(e.sessionId(), k -> new ArrayList<>()).add(e); }
    @Override public List<EpisodicEntry> searchEpisodic(String q, int k) { return episodic.values().stream().flatMap(List::stream).sorted(Comparator.comparing(EpisodicEntry::timestamp).reversed()).limit(k).toList(); }

    @Override
    public void storeSemantic(SemanticEntry entry) {
        try {
            if ((entry.embedding() == null || entry.embedding().length == 0) && embeddingModel != null) {
                float[] emb = embeddingModel.embed(entry.content());
                double[] v = new double[emb.length];
                for (int i = 0; i < emb.length; i++) v[i] = emb[i];
                entry = new SemanticEntry(entry.id(), entry.content(), v, entry.metadata(), 0.0, Instant.now());
            }
        } catch (Exception e) { log.debug("[Memory] Embedding 跳过: {}", e.getMessage()); }
        synchronized (semantic) { semantic.add(entry); }
    }

    @Override
    public List<SemanticEntry> searchSemantic(String query, int topK, double threshold) {
        if (semantic.isEmpty() || embeddingModel == null) return List.of();
        try {
            float[] qEmb = embeddingModel.embed(query);
            double[] qVec = new double[qEmb.length];
            for (int i = 0; i < qEmb.length; i++) qVec[i] = qEmb[i];
            return semantic.stream()
                    .map(e -> {
                        double sim = cosine(qVec, e.embedding());
                        return new SemanticEntry(e.id(), e.content(), e.embedding(), e.metadata(), sim, e.timestamp());
                    })
                    .filter(e -> e.similarity() >= threshold)
                    .sorted(Comparator.comparingDouble(SemanticEntry::similarity).reversed())
                    .limit(topK).toList();
        } catch (Exception e) {
            log.debug("[Memory] 语义检索回退: {}", e.getMessage());
            return semantic.stream().sorted(Comparator.comparing(SemanticEntry::timestamp).reversed()).limit(topK).toList();
        }
    }

    @Override public String getType() { return "dev"; }

    private double cosine(double[] a, double[] b) {
        if (a == null || b == null || a.length == 0 || b.length == 0) return 0;
        double dot = 0, nA = 0, nB = 0;
        for (int i = 0; i < Math.min(a.length, b.length); i++) { dot += a[i] * b[i]; nA += a[i] * a[i]; nB += b[i] * b[i]; }
        return dot / (Math.sqrt(nA) * Math.sqrt(nB) + 1e-10);
    }
}
