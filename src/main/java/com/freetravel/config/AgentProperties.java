package com.freetravel.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "freetravel")
public class AgentProperties {

    private Agent agent = new Agent();
    private Llm llm = new Llm();
    private RateLimit rateLimit = new RateLimit();

    @Data
    public static class Agent {
        private boolean mockLlm = true;
        private Executor executor = new Executor();
        private Critic critic = new Critic();

        @Data
        public static class Executor {
            private int poolSize = 2;
        }

        @Data
        public static class Critic {
            private int maxRetries = 2;
        }
    }

    @Data
    public static class Llm {
        private String apiKey = "";
        private String baseUrl = "https://api.openai.com/v1";
        private String model = "gpt-4o-mini";
    }

    @Data
    public static class RateLimit {
        private boolean enabled = true;
        /** 每窗口 plan 次数上限（按 userId 或 IP） */
        private int planMaxPerWindow = 10;
        /** 每窗口 replan 次数上限 */
        private int replanMaxPerWindow = 20;
        /** 窗口长度（分钟） */
        private int windowMinutes = 60;
        /** 单任务 Token 上限（Stub 估算）；0 表示不限制 */
        private int maxTokensPerTask = 50000;
    }
}
