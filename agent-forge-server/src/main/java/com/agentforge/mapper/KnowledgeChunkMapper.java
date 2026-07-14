package com.agentforge.mapper;

import org.springframework.context.annotation.Profile;

import com.agentforge.entity.KnowledgeChunkEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 知识块 Mapper — pgvector 向量检索
 */
@Profile("!dev")
@Mapper
public interface KnowledgeChunkMapper extends BaseMapper<KnowledgeChunkEntity> {

    /**
     * pgvector 余弦相似度检索（HNSW 索引加速）
     * <p>
     * embedding::vector <=> query_embedding::vector
     * 使用 pgvector 的余弦距离算子 <=>，值越小越相似。
     * 相似度 = 1 - cosine_distance
     */
    @Select("""
            SELECT c.id, c.kb_id, c.chunk_index, c.content, c.content_hash,
                   c.metadata, c.created_at,
                   1 - (c.embedding::vector <=> #{queryEmbedding}::vector) AS similarity
            FROM knowledge_chunk c
            WHERE c.kb_id = #{kbId}
              AND 1 - (c.embedding::vector <=> #{queryEmbedding}::vector) >= #{threshold}
            ORDER BY c.embedding::vector <=> #{queryEmbedding}::vector
            LIMIT #{topK}
            """)
    List<KnowledgeChunkEntity> searchByVector(@Param("queryEmbedding") String queryEmbedding,
                                               @Param("kbId") Long kbId,
                                               @Param("threshold") Double threshold,
                                               @Param("topK") Integer topK);

    /** 统计某知识库的块数量 */
    @Select("SELECT COUNT(*) FROM knowledge_chunk WHERE kb_id = #{kbId}")
    int countByKbId(@Param("kbId") Long kbId);

    /** 统计总字符数 */
    @Select("SELECT COALESCE(SUM(LENGTH(content)), 0) FROM knowledge_chunk WHERE kb_id = #{kbId}")
    long totalCharsByKbId(@Param("kbId") Long kbId);

    /** 删除某知识库的所有块 */
    @Select("DELETE FROM knowledge_chunk WHERE kb_id = #{kbId}")
    void deleteByKbId(@Param("kbId") Long kbId);
}
