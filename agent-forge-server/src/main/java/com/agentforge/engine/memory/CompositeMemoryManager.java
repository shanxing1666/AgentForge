package com.agentforge.engine.memory;

import com.agentforge.sdk.EpisodicEntry;
import com.agentforge.sdk.SemanticEntry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 生产模式记忆管理器 — 真实 EmbeddingModel 语义检索
 * <p>
 * 修复前：searchSemantic() 只是 sorted(similarity)，连 embedding 都没算
 * 修复后：storeSemantic() 调用 EmbeddingModel.embed() 生成真实向量，
 *         searchSemantic() 用余弦相似度做真实语义匹配
 */
@Slf4j
@Profile("!dev")
@Component
public class CompositeMemoryManager implements MemoryManager {

    private final RedisTemplate<String, Object> redisTemplate;
    private final EmbeddingModel embeddingModel;
    private final Duration workingMemoryTtl;
    private final Map<String, List<EpisodicEntry>> episodicStore = new ConcurrentHashMap<>();
    private final List<SemanticEntry> semanticStore = new ArrayList<>();

    public CompositeMemoryManager(RedisTemplate<String, Object> redisTemplate,
                                   EmbeddingModel embeddingModel) {
        this.redisTemplate = redisTemplate;
        this.embeddingModel = embeddingModel;
        this.workingMemoryTtl = Duration.ofHours(1);
        log.info("[Memory] 生产模式: EmbeddingModel 已注入, dims={}",
                safeGetDimensions());
    }

    @Override
    public void storeWorking(String sessionId, String key, Object value) {
        redisTemplate.opsForValue().set("memory:working:" + sessionId + ":" + key, value, workingMemoryTtl);
    }

    @Override
    public Optional<Object> getWorking(String sessionId, String key) {
        return Optional.ofNullable(redisTemplate.opsForValue().get("memory:working:" + sessionId + ":" + key));
    }

    @Override
    public void storeEpisodic(EpisodicEntry entry) {
        episodicStore.computeIfAbsent(entry.sessionId(), k -> new ArrayList<>()).add(entry);
    }

    @Override
    public List<EpisodicEntry> searchEpisodic(String query, int topK) {
        return episodicStore.values().stream()
                .flatMap(List::stream)
                .sorted(Comparator.comparing(EpisodicEntry::timestamp).reversed())
                .limit(topK).toList();
    }

    @Override
    public void storeSemantic(SemanticEntry entry) {
        try {
            // 用 EmbeddingModel 生成真实向量
            if (entry.embedding() == null || entry.embedding().length == 0) {
                float[] emb = embeddingModel.embed(entry.content());
                double[] vector = new double[emb.length];
                for (int i = 0; i < emb.length; i++) vector[i] = emb[i];
                entry = new SemanticEntry(entry.id(), entry.content(), vector,
                        entry.metadata(), 0.0, Instant.now());
            }
            synchronized (semanticStore) { semanticStore.add(entry); }
            log.debug("[Memory] 语义存储: '{}' → {}d vector",
                    entry.content().length() > 40 ? entry.content().substring(0, 40) + "..." : entry.content(),
                    entry.embedding().length);
        } catch (Exception e) {
            log.warn("[Memory] EmbeddingModel 不可用，跳过语义存储: {}", e.getMessage());
        }
    }

    @Override
    public List<SemanticEntry> searchSemantic(String query, int topK, double threshold) {
        if (semanticStore.isEmpty()) return List.of();
        try {
            // 生成查询向量
            float[] queryEmb = embeddingModel.embed(query);
            double[] queryVec = new double[queryEmb.length];
            for (int i = 0; i < queryEmb.length; i++) queryVec[i] = queryEmb[i];

            // 真实余弦相似度计算
            return semanticStore.stream()
                    .map(entry -> {
                        double sim = cosineSim(queryVec, entry.embedding());
                        return new SemanticEntry(entry.id(), entry.content(), entry.embedding(),
                                entry.metadata(), sim, entry.timestamp());
                    })
                    .filter(e -> e.similarity() >= threshold)
                    .sorted(Comparator.comparingDouble(SemanticEntry::similarity).reversed())
                    .limit(topK)
                    .toList();
        } catch (Exception e) {
            log.warn("[Memory] 语义检索失败，回退到时间排序: {}", e.getMessage());
            return semanticStore.stream()
                    .sorted(Comparator.comparing(SemanticEntry::timestamp).reversed())
                    .limit(topK).toList();
        }
    }

    @Override
    public String getType() { return "composite"; }

    private double cosineSim(double[] a, double[] b) {
        if (a == null || b == null || a.length == 0 || b.length == 0) return 0;
        double dot = 0, normA = 0, normB = 0;
        int len = Math.min(a.length, b.length);
        for (int i = 0; i < len; i++) { dot += a[i] * b[i]; normA += a[i] * a[i]; normB += b[i] * b[i]; }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB) + 1e-10);
    }

    private int safeGetDimensions() {
        try { return embeddingModel.dimensions(); } catch (Exception e) { return -1; }
    }
}
