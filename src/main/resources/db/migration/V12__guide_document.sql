-- M11 · 攻略文档元数据（向量在 Milvus，MySQL 存标题/URL/更新时间）
CREATE TABLE IF NOT EXISTS guide_document (
    document_id   VARCHAR(64)  NOT NULL PRIMARY KEY,
    destination_id VARCHAR(32) NOT NULL,
    title         VARCHAR(256) NULL,
    source_url    VARCHAR(512) NULL,
    chunk_count   INT          NOT NULL DEFAULT 0,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_guide_doc_dest (destination_id)
);
