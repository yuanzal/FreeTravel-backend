package com.freetravel.modules.knowledge.integration;

import com.freetravel.modules.knowledge.port.KnowledgeChatPort;
import org.springframework.stereotype.Component;



/**
 * mock-llm 或离线时的确定性回答。
 */
@Component
public class StubKnowledgeChatAdapter implements KnowledgeChatPort {

    @Override
    public String providerName() {
        return "stub";
    }

    @Override
    public String answerWithContext(String systemPrompt, String userPrompt) {
        System.out.println("stub=======================================");
        return """
                根据现有参考资料，建议先确认签证与交通方式，再按 2-3 天为一个区块安排行程。
                以上为演示 Stub 回答；配置 LLM API Key 后将基于检索片段生成更具体建议。
                """;
    }
}
