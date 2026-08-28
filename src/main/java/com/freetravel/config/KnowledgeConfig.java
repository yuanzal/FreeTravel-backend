package com.freetravel.config;

import com.freetravel.modules.knowledge.integration.BgeEmbeddingAdapter;
import com.freetravel.modules.knowledge.integration.DuckDuckGoWebSearchAdapter;
import com.freetravel.modules.knowledge.integration.TavilyWebSearchAdapter;
import com.freetravel.modules.knowledge.integration.HttpCrossEncoderRerankAdapter;
import com.freetravel.modules.knowledge.integration.KeywordRerankAdapter;
import com.freetravel.modules.knowledge.integration.OllamaEmbeddingAdapter;
import com.freetravel.modules.knowledge.integration.OllamaKnowledgeChatAdapter;
import com.freetravel.modules.knowledge.integration.OpenAiKnowledgeChatAdapter;
import com.freetravel.modules.knowledge.integration.StubEmbeddingAdapter;
import com.freetravel.modules.knowledge.integration.StubKnowledgeChatAdapter;
import com.freetravel.modules.knowledge.port.EmbeddingPort;
import com.freetravel.modules.knowledge.port.KnowledgeChatPort;
import com.freetravel.modules.knowledge.port.RerankPort;
import com.freetravel.modules.knowledge.port.WebSearchPort;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

@Configuration
@EnableConfigurationProperties(KnowledgeProperties.class)
public class KnowledgeConfig {

    @Bean
    @Primary
    EmbeddingPort embeddingPort(
            KnowledgeProperties properties,
            StubEmbeddingAdapter stub,
            BgeEmbeddingAdapter bge,
            OllamaEmbeddingAdapter ollama) {
        if (properties.isMock()) {
            return stub;
        }
        if ("ollama".equalsIgnoreCase(properties.getEmbedding().getProvider())) {
            return ollama;
        }
        return bge;
    }

    @Bean
    @Primary
    RerankPort rerankPort(
            KnowledgeProperties properties,
            HttpCrossEncoderRerankAdapter http,
            KeywordRerankAdapter keyword) {
        return properties.isMock() ? keyword : http;
    }

    @Bean
    @Primary
    WebSearchPort webSearchPort(
            KnowledgeProperties properties,
            TavilyWebSearchAdapter tavily,
            DuckDuckGoWebSearchAdapter duckDuckGo) {
        if ("duckduckgo".equalsIgnoreCase(properties.getWebSearch().getProvider())) {
            return duckDuckGo;
        }
        return tavily;
    }

    @Bean
    @Primary
    KnowledgeChatPort knowledgeChatPort(
            KnowledgeProperties properties,
            StubKnowledgeChatAdapter stub,
            OpenAiKnowledgeChatAdapter openAi,
            OllamaKnowledgeChatAdapter ollama) {
        if ("ollama".equalsIgnoreCase(properties.getChat().getProvider())) {
            return ollama;
        }
        if (properties.isMock()) {
            return stub;
        }
        return openAi;
    }
}
