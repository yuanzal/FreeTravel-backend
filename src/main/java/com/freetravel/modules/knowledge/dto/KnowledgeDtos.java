package com.freetravel.modules.knowledge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class KnowledgeDtos {

    private KnowledgeDtos() {}

    public enum RetrievalSource {
        VECTOR, WEB, MIXED, STUB
    }

    @Data
    public static class AskRequest {
        @NotBlank
        @Size(max = 32)
        private String destinationId;
        @NotBlank
        @Size(max = 512)
        private String question;
    }

    @Data
    @Builder
    public static class Citation {
        private String chunkId;
        private String documentId;
        private String title;
        private String excerpt;
        private String url;
        private double score;
        private RetrievalSource source;
    }

    @Data
    @Builder
    public static class AskResponse {
        private String answer;
        private List<Citation> citations;
        private RetrievalSource retrievalSource;
        private boolean webCorrected;
        private String model;
    }

    @Data
    @Builder
    public static class GuideBrief {
        private String documentId;
        private String destinationId;
        private String title;
        private String url;
        private Instant updatedAt;
        private int chunkCount;
    }

    @Data
    @Builder
    public static class ChunkHit {
        private String chunkId;
        private String documentId;
        private String destinationId;
        private String title;
        private String content;
        private String url;
        private int chunkIndex;
        private double denseScore;
        private double sparseScore;
        private double fusedScore;
        private RetrievalSource source;
    }

    @Data
    @Builder
    public static class RerankCandidate {
        private String id;
        private String text;
        private ChunkHit chunk;
        private RetrievalSource source;
    }

    @Data
    @Builder
    public static class EmbeddingResult {
        private float[] dense;
        /** tokenId -> weight for Milvus sparse / hybrid */
        private Map<Long, Float> sparse;
    }

    @Data
    @Builder
    public static class WebSearchResult {
        private String title;
        private String url;
        private String snippet;
    }

    @Data
    @Builder
    public static class IngestChunk {
        private int index;
        @NotBlank
        private String text;
    }

    @Data
    @Builder
    public static class IngestDocumentRequest {
        @NotBlank
        private String destinationId;
        @NotBlank
        private String documentId;
        private String title;
        private String url;
        private String markdown;
        private List<IngestChunk> chunks;
    }

    /** RabbitMQ 动态入库消息 */
    @Data
    @Builder
    public static class IngestMessage {
        private String action; // UPSERT | DELETE
        private String destinationId;
        private String documentId;
        private String title;
        private String url;
        private String markdown;
        private List<IngestChunk> chunks;
    }
}
