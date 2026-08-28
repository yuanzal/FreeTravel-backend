package com.freetravel.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "freetravel.knowledge")
public class KnowledgeProperties {

    /** true = 内存 Stub，不连 Milvus/RabbitMQ */
    private boolean mock = true;

    private Milvus milvus = new Milvus();
    private Embedding embedding = new Embedding();
    private Rerank rerank = new Rerank();
    private WebSearch webSearch = new WebSearch();
    private Crag crag = new Crag();
    private Chat chat = new Chat();
    private Rabbit rabbit = new Rabbit();

    @Data
    public static class Milvus {
        private String host = "127.0.0.1";
        private int port = 19530;
        private String collection = "guide_chunks";
        private int denseDim = 1024;
        private boolean hybrid = true;
    }

    @Data
    public static class Embedding {
        /** bge | ollama */
        private String provider = "bge";
        /** OpenAI 兼容 embedding 服务（TEI / Xinference / 自建 BGE） */
        private String baseUrl = "http://127.0.0.1:8081/v1";
        private String model = "bge-m3";
        private String apiKey = "";
        private String ollamaBaseUrl = "http://127.0.0.1:11434";
        private String ollamaModel = "bge-m3";
    }

    @Data
    public static class Rerank {
        /** false = 不连 HTTP，直接 keyword 降级（本机未起 8082 时） */
        private boolean enabled = true;
        private String baseUrl = "http://127.0.0.1:8082";
        private String path = "/rerank";
        private String model = "bge-reranker-v2-m3";
        private String apiKey = "";
    }

    @Data
    public static class WebSearch {
        private boolean enabled = true;
        /** tavily | duckduckgo */
        private String provider = "tavily";
        private String baseUrl = "https://api.tavily.com";
        private String apiKey = "";
        private int maxResults = 5;
    }

    @Data
    public static class Crag {
        /** 混合检索 top1 fused score 低于此值触发 Web 纠正 */
        private double relevanceThreshold = 0.42;
        private int minChunks = 1;
        private boolean webFallback = true;
        private int retrieveTopK = 12;
        private int rerankTopK = 5;
    }

    @Data
    public static class Chat {
        /** openai | ollama — openai 复用 freetravel.llm */
        private String provider = "openai";
        private String ollamaBaseUrl = "http://127.0.0.1:11434";
        private String ollamaModel = "qwen2.5:7b";
    }

    @Data
    public static class Rabbit {
        private boolean enabled = false;
        private String ingestQueue = "freetravel.guide.ingest";
        private String ingestExchange = "freetravel.guide";
        private String ingestRoutingKey = "ingest";
    }
}
