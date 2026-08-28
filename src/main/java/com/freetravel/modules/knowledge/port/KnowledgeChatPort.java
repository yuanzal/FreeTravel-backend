package com.freetravel.modules.knowledge.port;

/**
 * 攻略问答专用 LLM（OpenAI 兼容 / Ollama），与 agent {@code LlmPort} 解耦。
 */
public interface KnowledgeChatPort {

    String providerName();

    String answerWithContext(String systemPrompt, String userPrompt);
}
