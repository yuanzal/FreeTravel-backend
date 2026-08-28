package com.freetravel.modules.knowledge.port;

import com.freetravel.modules.knowledge.dto.KnowledgeDtos.IngestDocumentRequest;

/**
 * 攻略入库：爬虫 / RabbitMQ / 人工触发。
 */
public interface GuideIngestPort {

    void upsert(IngestDocumentRequest request);

    void deleteDocument(String destinationId, String documentId);
}
