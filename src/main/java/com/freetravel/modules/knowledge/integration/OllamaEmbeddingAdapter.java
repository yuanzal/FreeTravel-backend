package com.freetravel.modules.knowledge.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.freetravel.config.KnowledgeProperties;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.EmbeddingResult;
import com.freetravel.modules.knowledge.port.EmbeddingPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Ollama {@code /api/embeddings} 预留接口，便于本地 BGE / nomic-embed 等模型。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OllamaEmbeddingAdapter implements EmbeddingPort {

    private final KnowledgeProperties properties;
    private final ObjectMapper objectMapper;
    private final StubEmbeddingAdapter stubFallback;

    @Override
    public EmbeddingResult embed(String text) {
        KnowledgeProperties.Embedding cfg = properties.getEmbedding();
        try {
            RestClient client = RestClient.builder().baseUrl(cfg.getOllamaBaseUrl()).build();
            String body = objectMapper.writeValueAsString(Map.of(
                    "model", cfg.getOllamaModel(),
                    "prompt", text));
            String raw = client.post()
                    .uri("/api/embeddings")
                    .body(body)
                    .retrieve()
                    .body(String.class);
            JsonNode root = objectMapper.readTree(raw);
            JsonNode emb = root.path("embedding");
            float[] dense = new float[emb.size()];
            for (int i = 0; i < emb.size(); i++) {
                dense[i] = (float) emb.get(i).asDouble();
            }
            return EmbeddingResult.builder().dense(dense).sparse(new HashMap<>()).build();
        } catch (Exception e) {
            log.warn("Ollama embedding failed, fallback stub: {}", e.getMessage());
            return stubFallback.embed(text);
        }
    }

    @Override
    public List<EmbeddingResult> embedBatch(List<String> texts) {
        return texts.stream().map(this::embed).toList();
    }

    @Override
    public int denseDimension() {
        return properties.getMilvus().getDenseDim();
    }

    @Override
    public boolean supportsSparse() {
        return false;
    }
}
