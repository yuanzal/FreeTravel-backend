package com.freetravel.modules.knowledge.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.freetravel.config.KnowledgeProperties;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.RerankCandidate;
import com.freetravel.modules.knowledge.port.RerankPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * HTTP Cross-Encoder rerank（TEI / 自建 bge-reranker-v2-m3 服务）。
 * 请求体兼容 Cohere 风格：{@code { query, documents: [text...], top_n }}。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HttpCrossEncoderRerankAdapter implements RerankPort {

    private final KnowledgeProperties properties;
    private final ObjectMapper objectMapper;
    private final KeywordRerankAdapter keywordFallback;

    @Override
    public List<RerankCandidate> rerank(String query, List<RerankCandidate> candidates, int topN) {
        if (candidates.isEmpty()) {
            return List.of();
        }
        KnowledgeProperties.Rerank cfg = properties.getRerank();
        if (!cfg.isEnabled()) {
            return keywordFallback.rerank(query, candidates, topN);
        }
        try {
            List<String> docs = candidates.stream().map(RerankCandidate::getText).toList();
            RestClient client = RestClient.builder().baseUrl(cfg.getBaseUrl()).build();
            String body = objectMapper.writeValueAsString(Map.of(
                    "model", cfg.getModel(),
                    "query", query,
                    "documents", docs,
                    "top_n", topN));
            RestClient.RequestHeadersSpec<?> req = client.post()
                    .uri(cfg.getPath())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body);
            if (cfg.getApiKey() != null && !cfg.getApiKey().isBlank()) {
                req = req.header(HttpHeaders.AUTHORIZATION, "Bearer " + cfg.getApiKey());
            }
            String raw = req.retrieve().body(String.class);
            JsonNode results = objectMapper.readTree(raw).path("results");
            List<ScoredIndex> scored = new ArrayList<>();
            for (JsonNode r : results) {
                scored.add(new ScoredIndex(r.path("index").asInt(), r.path("relevance_score").asDouble()));
            }
            scored.sort(Comparator.comparingDouble(ScoredIndex::score).reversed());
            List<RerankCandidate> out = new ArrayList<>();
            for (ScoredIndex si : scored.stream().limit(topN).toList()) {
                if (si.index() >= 0 && si.index() < candidates.size()) {
                    out.add(candidates.get(si.index()));
                }
            }
            return out.isEmpty() ? keywordFallback.rerank(query, candidates, topN) : out;
        } catch (Exception e) {
            log.warn("Cross-encoder rerank failed, fallback keyword: {}", e.getMessage());
            return keywordFallback.rerank(query, candidates, topN);
        }
    }

    private record ScoredIndex(int index, double score) {}
}
