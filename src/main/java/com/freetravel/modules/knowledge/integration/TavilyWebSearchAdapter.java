package com.freetravel.modules.knowledge.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.freetravel.config.KnowledgeProperties;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.WebSearchResult;
import com.freetravel.modules.knowledge.port.WebSearchPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * CRAG Web 纠正：Tavily Search API（需 {@code TAVILY_API_KEY}）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TavilyWebSearchAdapter implements WebSearchPort {

    private final KnowledgeProperties properties;
    private final ObjectMapper objectMapper;

    @Override
    public List<WebSearchResult> search(String query, int limit) {
        if (!properties.getWebSearch().isEnabled()) {
            return List.of();
        }
        KnowledgeProperties.WebSearch cfg = properties.getWebSearch();
        String apiKey = cfg.getApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("Tavily web search skipped: freetravel.knowledge.web-search.api-key / TAVILY_API_KEY is empty");
            return List.of();
        }
        int cap = Math.min(Math.max(1, limit), cfg.getMaxResults());
        try {
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(Duration.ofSeconds(8));
            factory.setReadTimeout(Duration.ofSeconds(20));
            RestClient client = RestClient.builder()
                    .baseUrl(cfg.getBaseUrl())
                    .requestFactory(factory)
                    .build();
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("query", query);
            payload.put("max_results", cap);
            payload.put("search_depth", "basic");
            payload.put("include_answer", false);
            payload.put("auto_parameters", false);
            log.info("Tavily search query={}", query);
            String raw = client.post()
                    .uri("/search")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(objectMapper.writeValueAsString(payload))
                    .retrieve()
                    .body(String.class);
            if (raw == null || raw.isBlank()) {
                return List.of();
            }
            JsonNode results = objectMapper.readTree(raw).path("results");
            List<WebSearchResult> out = new ArrayList<>();
            if (!results.isArray()) {
                return out;
            }
            for (JsonNode n : results) {
                if (out.size() >= cap) {
                    break;
                }
                String url = n.path("url").asText("");
                if (url.isBlank()) {
                    continue;
                }
                out.add(WebSearchResult.builder()
                        .url(url)
                        .title(n.path("title").asText(""))
                        .snippet(n.path("content").asText(""))
                        .build());
            }
            return out;
        } catch (Exception e) {
            log.warn("Tavily web search failed: {}", e.getMessage());
            return List.of();
        }
    }
}
