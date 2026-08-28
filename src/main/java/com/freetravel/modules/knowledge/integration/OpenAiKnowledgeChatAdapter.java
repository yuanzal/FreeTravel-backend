package com.freetravel.modules.knowledge.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.freetravel.config.AgentProperties;
import com.freetravel.modules.knowledge.port.KnowledgeChatPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * 复用 {@code freetravel.llm}（DashScope 兼容 OpenAI）生成带引用的攻略回答。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OpenAiKnowledgeChatAdapter implements KnowledgeChatPort {

    private final AgentProperties agentProperties;
    private final ObjectMapper objectMapper;
    private final StubKnowledgeChatAdapter stubFallback;

    @Override
    public String providerName() {
        AgentProperties.Llm llm = agentProperties.getLlm();
        return "openai:" + llm.getModel();
    }

    @Override
    public String answerWithContext(String systemPrompt, String userPrompt) {
        AgentProperties.Llm llm = agentProperties.getLlm();
        if (llm.getApiKey() == null || llm.getApiKey().isBlank()) {
            return stubFallback.answerWithContext(systemPrompt, userPrompt);
        }
        try {
            RestClient client = RestClient.builder().baseUrl(llm.getBaseUrl()).build();
            String body = objectMapper.writeValueAsString(Map.of(
                    "model", llm.getModel(),
                    "temperature", 0.3,
                    "messages", List.of(
                            Map.of("role", "system", "content", systemPrompt),
                            Map.of("role", "user", "content", userPrompt))));
            String raw = client.post()
                    .uri("/chat/completions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + llm.getApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);
            JsonNode choices = objectMapper.readTree(raw).path("choices");
            if (choices.isArray() && !choices.isEmpty()) {
                return choices.get(0).path("message").path("content").asText("");
            }
        } catch (Exception e) {
            log.warn("Knowledge chat failed, fallback stub: {}", e.getMessage());
        }
        return stubFallback.answerWithContext(systemPrompt, userPrompt);
    }
}
