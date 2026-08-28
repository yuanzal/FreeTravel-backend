package com.freetravel.modules.knowledge.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.freetravel.config.KnowledgeProperties;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.IngestDocumentRequest;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.IngestMessage;
import com.freetravel.modules.knowledge.service.KnowledgeQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * RabbitMQ 动态入库：爬虫 / 离线 job 推送 JSON，服务端 embedding + 写 Milvus + MySQL。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "freetravel.knowledge.rabbit.enabled", havingValue = "true")
public class GuideIngestListener {

    private final KnowledgeQueryService knowledgeQueryService;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = "#{@knowledgeIngestQueue.name}")
    public void onMessage(String payload) {
        try {
            IngestMessage msg = objectMapper.readValue(payload, IngestMessage.class);
            if ("DELETE".equalsIgnoreCase(msg.getAction())) {
                knowledgeQueryService.deleteGuide(msg.getDestinationId(), msg.getDocumentId());
                log.info("Guide deleted via MQ: {} / {}", msg.getDestinationId(), msg.getDocumentId());
                return;
            }
            IngestDocumentRequest req = IngestDocumentRequest.builder()
                    .destinationId(msg.getDestinationId())
                    .documentId(msg.getDocumentId())
                    .title(msg.getTitle())
                    .url(msg.getUrl())
                    .markdown(msg.getMarkdown())
                    .chunks(msg.getChunks())
                    .build();
            knowledgeQueryService.upsertGuide(req);
            log.info("Guide ingested via MQ: {} / {} chunks={}", msg.getDestinationId(), msg.getDocumentId(),
                    req.getChunks() != null ? req.getChunks().size() : "auto");
        } catch (Exception e) {
            log.error("Guide ingest MQ failed: {}", e.getMessage(), e);
            throw new IllegalStateException(e);
        }
    }
}
