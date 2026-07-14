package com.agentforge.engine.knowledge;

import org.springframework.context.annotation.Profile;

import com.agentforge.entity.KnowledgeChunkEntity;
import com.agentforge.engine.rag.RagPipeline;
import com.agentforge.mapper.KnowledgeChunkMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 真实的 pgvector 知识库实现 — 使用 Spring AI EmbeddingModel
 */
@Slf4j
@Profile("!dev")
@Component
public class PgVectorKnowledgeBase implements KnowledgeBase {

    private final KnowledgeChunkMapper chunkMapper;
    private final EmbeddingModel embeddingModel;
    private final RagPipeline ragPipeline;
    private final Map<String, Long> kbNameToId = new ConcurrentHashMap<>();
    private final AtomicLong nextKbId = new AtomicLong(0);

    public PgVectorKnowledgeBase(KnowledgeChunkMapper chunkMapper,
                                  EmbeddingModel embeddingModel,
                                  RagPipeline ragPipeline) {
        this.chunkMapper = chunkMapper;
        this.embeddingModel = embeddingModel;
        this.ragPipeline = ragPipeline;
        try {
            log.info("[PgVectorKB] 初始化: embeddingModel dims={}", embeddingModel.dimensions());
        } catch (Exception e) {
            log.warn("[PgVectorKB] EmbeddingModel 连接失败(API Key未配置或网络不通): {}。向量检索将在首次调用时初始化。", e.getMessage());
        }
    }

    @Override
    public String getName() { return "pgvector"; }

    @Override
    @Transactional
    public void ingest(String content, Map<String, Object> metadata) {
        long start = System.currentTimeMillis();
        List<String> chunks = ragPipeline.chunk(content);
        String kbName = (String) metadata.getOrDefault("kb_name", "default");
        Long kbId = kbNameToId.computeIfAbsent(kbName, k -> nextKbId.incrementAndGet());

        // 批量生成向量并写入
        List<float[]> embeddings = embeddingModel.embed(chunks);
        for (int i = 0; i < chunks.size(); i++) {
            KnowledgeChunkEntity entity = new KnowledgeChunkEntity();
            entity.setKbId(kbId);
            entity.setChunkIndex(i);
            entity.setContent(chunks.get(i));
            entity.setContentHash(sha256(chunks.get(i)));
            entity.setEmbedding(convertToDoubleArray(embeddings.get(i)));
            entity.setMetadataJson(com.alibaba.fastjson2.JSON.toJSONString(metadata));
            entity.setCreatedAt(LocalDateTime.now());
            chunkMapper.insert(entity);
        }
        log.info("[PgVectorKB] 摄入: kb='{}', {} chunks, {}ms", kbName, chunks.size(), System.currentTimeMillis() - start);
    }

    @Override
    public void ingestBatch(List<Map.Entry<String, Map<String, Object>>> documents) {
        for (var doc : documents) ingest(doc.getKey(), doc.getValue());
    }

    @Override
    public List<KnowledgeChunk> search(String query, int topK, double threshold) {
        long start = System.currentTimeMillis();
        float[] queryEmb = embeddingModel.embed(query);
        String vectorStr = java.util.Arrays.toString(convertToDoubleArray(queryEmb));

        List<KnowledgeChunk> results = new ArrayList<>();
        for (Long kbId : kbNameToId.values()) {
            List<KnowledgeChunkEntity> rows = chunkMapper.searchByVector(vectorStr, kbId, threshold, topK);
            for (KnowledgeChunkEntity row : rows) {
                results.add(new KnowledgeChunk(
                        String.valueOf(row.getId()), row.getContent(),
                        parseMetadata(row.getMetadataJson()), 0.9,
                        row.getCreatedAt() != null ? row.getCreatedAt().atZone(java.time.ZoneId.systemDefault()).toInstant() : Instant.now()));
            }
        }
        log.info("[PgVectorKB] 检索: '{}' → {} results, {}ms", query, results.size(), System.currentTimeMillis() - start);
        return results;
    }

    @Override
    public KnowledgeBaseStats getStats() {
        int chunks = 0; long chars = 0;
        for (Long kbId : kbNameToId.values()) {
            chunks += chunkMapper.countByKbId(kbId);
            chars += chunkMapper.totalCharsByKbId(kbId);
        }
        return new KnowledgeBaseStats("pgvector", kbNameToId.size(), chunks, chars);
    }

    @Override
    @Transactional
    public void delete() {
        for (Long kbId : kbNameToId.values()) chunkMapper.deleteByKbId(kbId);
        kbNameToId.clear();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseMetadata(String json) {
        try { return json != null ? com.alibaba.fastjson2.JSON.parseObject(json, Map.class) : Map.of(); }
        catch (Exception e) { return Map.of(); }
    }

    private double[] convertToDoubleArray(float[] floats) {
        double[] d = new double[floats.length];
        for (int i = 0; i < floats.length; i++) d[i] = floats[i];
        return d;
    }

    private double[] convertToDoubleArray(Double[] arr) {
        double[] d = new double[arr.length];
        for (int i = 0; i < arr.length; i++) d[i] = arr[i];
        return d;
    }

    private String sha256(String content) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(content.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (Exception e) { return Integer.toHexString(content.hashCode()); }
    }
}
