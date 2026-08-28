package com.freetravel.modules.knowledge.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.freetravel.config.KnowledgeProperties;
import com.freetravel.modules.knowledge.port.KnowledgeChatPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

/**
 * Ollama 本地对话预留：{@code POST /api/chat}。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OllamaKnowledgeChatAdapter implements KnowledgeChatPort {

    private final KnowledgeProperties properties;
    private final ObjectMapper objectMapper;
    private final StubKnowledgeChatAdapter stubFallback;

    @Override
    public String providerName() {
        return "ollama:" + properties.getChat().getOllamaModel();
    }

    @Override
    public String answerWithContext(String systemPrompt, String userPrompt) {
        KnowledgeProperties.Chat cfg = properties.getChat();
        try {
            RestClient client = RestClient.builder().baseUrl(cfg.getOllamaBaseUrl()).build();
            String body = objectMapper.writeValueAsString(Map.of(
                    "model", cfg.getOllamaModel(),
                    "stream", false,
                    "messages", new Object[]{
                            Map.of("role", "system", "content", systemPrompt),
                            Map.of("role", "user", "content", userPrompt)
                    }));
            String raw = client.post().uri("/api/chat").body(body).retrieve().body(String.class);
            JsonNode content = objectMapper.readTree(raw).path("message").path("content");
            if (!content.isMissingNode()) {
                return content.asText("");
            }
        } catch (Exception e) {
            log.warn("Ollama chat failed: {}", e.getMessage());
        }
        return stubFallback.answerWithContext(systemPrompt, userPrompt);
    }
}
