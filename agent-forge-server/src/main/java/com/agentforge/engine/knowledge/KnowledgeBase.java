package com.agentforge.engine.knowledge;

import java.util.List;
import java.util.Map;

/**
 * 知识库接口 — RAG Pipeline 的核心抽象
 */
public interface KnowledgeBase {

    /** 知识库名称 */
    String getName();

    /** 摄入文档 */
    void ingest(String content, Map<String, Object> metadata);

    /** 批量摄入文档 */
    void ingestBatch(List<Map.Entry<String, Map<String, Object>>> documents);

    /** 检索相关知识 */
    List<KnowledgeChunk> search(String query, int topK, double threshold);

    /** 获取知识库统计信息 */
    KnowledgeBaseStats getStats();

    /** 删除知识库 */
    void delete();
}
