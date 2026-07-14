-- AgentForge 数据库初始化脚本
-- 在 postgres 容器首次启动时自动执行

-- 启用 pgvector 扩展
CREATE EXTENSION IF NOT EXISTS vector;

-- ===================== 业务表 =====================

-- Agent 定义表
CREATE TABLE IF NOT EXISTS agent_definition (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(128)  NOT NULL,
    description     TEXT,
    agent_type      VARCHAR(32)   NOT NULL DEFAULT 'react',       -- react | plan_execute | reflection
    system_prompt   TEXT,
    model_config    JSONB         NOT NULL DEFAULT '{}',           -- {provider, model, temperature, maxTokens}
    tool_ids        BIGINT[]      DEFAULT '{}',                   -- 关联工具ID列表
    knowledge_ids   BIGINT[]      DEFAULT '{}',                   -- 关联知识库ID列表
    config          JSONB         NOT NULL DEFAULT '{}',           -- 扩展配置
    status          VARCHAR(16)   NOT NULL DEFAULT 'draft',        -- draft | active | archived
    created_at      TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP     NOT NULL DEFAULT NOW()
);

-- 工具注册表
CREATE TABLE IF NOT EXISTS tool_registry (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(128)  NOT NULL UNIQUE,
    description     TEXT,
    tool_type       VARCHAR(32)   NOT NULL DEFAULT 'mcp',          -- mcp | builtin | http
    endpoint        VARCHAR(512),                                  -- MCP/HTTP 端点
    schema_json     JSONB         NOT NULL DEFAULT '{}',           -- 工具参数 Schema
    config          JSONB         NOT NULL DEFAULT '{}',           -- 认证配置等
    status          VARCHAR(16)   NOT NULL DEFAULT 'active',
    created_at      TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP     NOT NULL DEFAULT NOW()
);

-- 知识库表
CREATE TABLE IF NOT EXISTS knowledge_base (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(128)  NOT NULL,
    description     TEXT,
    kb_type         VARCHAR(32)   NOT NULL DEFAULT 'document',     -- document | qa | code
    embedding_model VARCHAR(128)  NOT NULL DEFAULT 'text-embedding-3-small',
    config          JSONB         NOT NULL DEFAULT '{}',
    doc_count       INTEGER       NOT NULL DEFAULT 0,
    chunk_count     INTEGER       NOT NULL DEFAULT 0,
    status          VARCHAR(16)   NOT NULL DEFAULT 'active',
    created_at      TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP     NOT NULL DEFAULT NOW()
);

-- 知识块向量表（pgvector）
CREATE TABLE IF NOT EXISTS knowledge_chunk (
    id              BIGSERIAL PRIMARY KEY,
    kb_id           BIGINT        NOT NULL REFERENCES knowledge_base(id),
    chunk_index     INTEGER       NOT NULL,
    content         TEXT          NOT NULL,
    content_hash    VARCHAR(64)   NOT NULL,
    embedding       vector(1536),                                  -- OpenAI text-embedding-3-small = 1536维
    metadata        JSONB         NOT NULL DEFAULT '{}',
    created_at      TIMESTAMP     NOT NULL DEFAULT NOW()
);

-- 向量索引（IVFFlat 近似搜索）
CREATE INDEX IF NOT EXISTS idx_chunk_embedding
    ON knowledge_chunk USING ivfflat (embedding vector_cosine_ops) WITH (lists = 100);

-- ===================== 执行记录表 =====================

-- Agent 执行会话表
CREATE TABLE IF NOT EXISTS agent_session (
    id              BIGSERIAL PRIMARY KEY,
    agent_id        BIGINT        NOT NULL,
    user_id         BIGINT,
    session_key     VARCHAR(64)   NOT NULL UNIQUE,
    status          VARCHAR(16)   NOT NULL DEFAULT 'running',      -- running | completed | failed | cancelled
    input_data      JSONB,
    output_data     JSONB,
    trace_id        VARCHAR(128),                                  -- OpenTelemetry Trace ID
    token_usage     JSONB         NOT NULL DEFAULT '{}',           -- {prompt, completion, total}
    latency_ms      BIGINT,
    error_message   TEXT,
    started_at      TIMESTAMP     NOT NULL DEFAULT NOW(),
    completed_at    TIMESTAMP
);
CREATE INDEX idx_session_agent ON agent_session(agent_id);
CREATE INDEX idx_session_trace ON agent_session(trace_id);
CREATE INDEX idx_session_status ON agent_session(status);

-- Agent 执行步骤记录表（Episodic Memory）
CREATE TABLE IF NOT EXISTS agent_step (
    id              BIGSERIAL PRIMARY KEY,
    session_id      BIGINT        NOT NULL REFERENCES agent_session(id),
    step_index      INTEGER       NOT NULL,
    step_type       VARCHAR(32)   NOT NULL,                        -- reasoning | action | observation | reflection
    thought         TEXT,                                          -- 思考链内容
    tool_name       VARCHAR(128),                                  -- 调用的工具名
    tool_input      JSONB,
    tool_output     JSONB,
    status          VARCHAR(16)   NOT NULL DEFAULT 'running',      -- running | success | failed
    latency_ms      BIGINT,
    token_usage     JSONB         NOT NULL DEFAULT '{}',
    created_at      TIMESTAMP     NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_step_session ON agent_step(session_id);

-- ===================== 评测表 =====================

-- 评测数据集表
CREATE TABLE IF NOT EXISTS eval_dataset (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(128)  NOT NULL,
    description     TEXT,
    case_count      INTEGER       NOT NULL DEFAULT 0,
    created_at      TIMESTAMP     NOT NULL DEFAULT NOW()
);

-- 评测用例表
CREATE TABLE IF NOT EXISTS eval_case (
    id              BIGSERIAL PRIMARY KEY,
    dataset_id      BIGINT        NOT NULL REFERENCES eval_dataset(id),
    input_text      TEXT          NOT NULL,
    expected_output TEXT,
    expected_tools  JSONB         DEFAULT '[]',                    -- 预期调用的工具
    dimensions      JSONB         NOT NULL DEFAULT '["accuracy","efficiency","stability"]',
    created_at      TIMESTAMP     NOT NULL DEFAULT NOW()
);

-- 评测结果表
CREATE TABLE IF NOT EXISTS eval_result (
    id              BIGSERIAL PRIMARY KEY,
    case_id         BIGINT        NOT NULL REFERENCES eval_case(id),
    session_id      BIGINT        REFERENCES agent_session(id),
    score           DECIMAL(5,2),
    scores_detail   JSONB         NOT NULL DEFAULT '{}',           -- {accuracy: 9.2, efficiency: 8.5, stability: 10}
    latency_ms      BIGINT,
    token_usage     JSONB         NOT NULL DEFAULT '{}',
    pass            BOOLEAN       NOT NULL DEFAULT FALSE,
    error_msg       TEXT,
    created_at      TIMESTAMP     NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_eval_case ON eval_result(case_id);

-- ===================== 用户表 =====================

CREATE TABLE IF NOT EXISTS "user" (
    id              BIGSERIAL PRIMARY KEY,
    username        VARCHAR(64)   NOT NULL UNIQUE,
    password        VARCHAR(256)  NOT NULL,
    display_name    VARCHAR(128),
    role            VARCHAR(32)   NOT NULL DEFAULT 'user',          -- admin | user
    status          VARCHAR(16)   NOT NULL DEFAULT 'active',
    created_at      TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP     NOT NULL DEFAULT NOW()
);

-- 默认管理员账号
INSERT INTO "user" (username, password, display_name, role)
VALUES ('admin', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iAt6Z5EH', '管理员', 'admin')
ON CONFLICT (username) DO NOTHING;
