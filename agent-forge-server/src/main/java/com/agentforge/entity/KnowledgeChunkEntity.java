package com.agentforge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 知识块实体 — 对应 PostgreSQL knowledge_chunk 表（含 pgvector 向量字段）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("knowledge_chunk")
public class KnowledgeChunkEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("kb_id")
    private Long kbId;

    @TableField("chunk_index")
    private Integer chunkIndex;

    private String content;

    @TableField("content_hash")
    private String contentHash;

    /** pgvector 向量 (1536维) — 通过 MyBatis-Plus TypeHandler 处理 */
    private double[] embedding;

    @TableField("metadata")
    private String metadataJson;

    private LocalDateTime createdAt;
}
