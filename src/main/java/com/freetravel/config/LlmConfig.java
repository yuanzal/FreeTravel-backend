package com.freetravel.config;

import com.freetravel.modules.agent.llm.LlmPort;
import com.freetravel.modules.agent.llm.OpenAiLlmAdapter;
import com.freetravel.modules.agent.llm.StubLlmAdapter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

@Configuration
@EnableConfigurationProperties(AgentProperties.class)
public class LlmConfig {

    @Bean
    @Primary
    @ConditionalOnProperty(name = "freetravel.agent.mock-llm", havingValue = "true", matchIfMissing = true)
    public LlmPort stubLlmPort(StubLlmAdapter adapter) {
        return adapter;
    }

    @Bean
    @Primary
    @ConditionalOnProperty(name = "freetravel.agent.mock-llm", havingValue = "false")
    public LlmPort openAiLlmPort(OpenAiLlmAdapter adapter) {
        return adapter;
    }
}
