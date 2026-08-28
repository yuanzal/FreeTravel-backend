package com.freetravel.modules.knowledge.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.freetravel.config.KnowledgeProperties;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.EmbeddingResult;
import com.freetravel.modules.knowledge.port.EmbeddingPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * OpenAI 兼容 BGE embedding（TEI / Xinference / vLLM embeddings）。
 * 响应可含 {@code sparse_embeddings} 供 Milvus 混合检索。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BgeEmbeddingAdapter implements EmbeddingPort {

    private final KnowledgeProperties properties;
    private final ObjectMapper objectMapper;
    private final StubEmbeddingAdapter stubFallback;

    @Override
    public EmbeddingResult embed(String text) {
        return embedBatch(List.of(text)).get(0);
    }

    @Override
    public List<EmbeddingResult> embedBatch(List<String> texts) {
        KnowledgeProperties.Embedding cfg = properties.getEmbedding();
        try {
            RestClient client = RestClient.builder().baseUrl(cfg.getBaseUrl()).build();
            String body = objectMapper.writeValueAsString(Map.of(
                    "model", cfg.getModel(),
                    "input", texts));
            RestClient.RequestHeadersSpec<?> req = client.post()
                    .uri("/embeddings")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body);
            if (cfg.getApiKey() != null && !cfg.getApiKey().isBlank()) {
                req = req.header(HttpHeaders.AUTHORIZATION, "Bearer " + cfg.getApiKey());
            }
            String raw = req.retrieve().body(String.class);
            return parseResponse(raw, texts.size());
        } catch (Exception e) {
            log.warn("BGE embedding failed, fallback stub: {}", e.getMessage());
            return stubFallback.embedBatch(texts);
        }
    }

    @Override
    public int denseDimension() {
        return properties.getMilvus().getDenseDim();
    }

    @Override
    public boolean supportsSparse() {
        return true;
    }

    private List<EmbeddingResult> parseResponse(String raw, int expected) throws Exception {
        JsonNode root = objectMapper.readTree(raw);
        JsonNode data = root.path("data");
        List<EmbeddingResult> out = new ArrayList<>();
        for (int i = 0; i < data.size(); i++) {
            JsonNode item = data.get(i);
            float[] dense = parseDense(item.path("embedding"));
            Map<Long, Float> sparse = parseSparse(item.path("sparse_embedding"));
            out.add(EmbeddingResult.builder().dense(dense).sparse(sparse).build());
        }
        while (out.size() < expected) {
            out.add(stubFallback.embed(""));
        }
        return out;
    }

    private float[] parseDense(JsonNode node) {
        if (!node.isArray()) {
            return stubFallback.embed("").getDense();
        }
        float[] v = new float[node.size()];
        for (int i = 0; i < node.size(); i++) {
            v[i] = (float) node.get(i).asDouble();
        }
        return v;
    }

    private Map<Long, Float> parseSparse(JsonNode node) {
        Map<Long, Float> map = new HashMap<>();
        if (node.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> it = node.fields();
            while (it.hasNext()) {
                Map.Entry<String, JsonNode> e = it.next();
                map.put(Long.parseLong(e.getKey()), (float) e.getValue().asDouble());
            }
        } else if (node.isArray()) {
            for (JsonNode pair : node) {
                if (pair.size() >= 2) {
                    map.put(pair.get(0).asLong(), (float) pair.get(1).asDouble());
                }
            }
        }
        return map;
    }
}
