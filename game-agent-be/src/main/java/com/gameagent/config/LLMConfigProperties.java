package com.gameagent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * LLM 可配置参数（支持环境变量动态切换）
 */
@Data
@Component
@ConfigurationProperties(prefix = "langchain4j")
public class LLMConfigProperties {

    private OpenAiConfig openai = new OpenAiConfig();
    private AgentConfig agent = new AgentConfig();
    private MemoryConfig memory = new MemoryConfig();
    private RagConfig rag = new RagConfig();
    private ContextConfig context = new ContextConfig();

    @Data
    public static class OpenAiConfig {
        private String apiKey = "demo";
        private String model = "gpt-4o-mini";
        private String embeddingModel = "text-embedding-ada-002";
        private String baseUrl;
        private double temperature = 0.3;
        private int maxTokens = 2048;
        private String timeout = "120s";
        private double topP = 0.9;
        private double frequencyPenalty = 0.0;
        private double presencePenalty = 0.0;
        private int maxRetries = 3;
        private boolean logRequests = false;
    }

    @Data
    public static class AgentConfig {
        private int maxIterations = 10;
        private int toolCallbackInterruptWindow = 3;
    }

    @Data
    public static class MemoryConfig {
        private int maxStories = 100;
        private int maxMessages = 50;
    }

    @Data
    public static class RagConfig {
        private int chunkSize = 500;
        private int topK = 5;
        private double semanticWeight = 0.6;
        private Map<String, IntentWeight> intentWeights = Map.of();

        @Data
        public static class IntentWeight {
            private double semantic;
            private double keyword;
            private int extraTopk = 5;

            public IntentWeight() {}
            public IntentWeight(double semantic, double keyword) {
                this.semantic = semantic;
                this.keyword = keyword;
            }
            public IntentWeight(double semantic, double keyword, int extraTopk) {
                this.semantic = semantic;
                this.keyword = keyword;
                this.extraTopk = extraTopk;
            }
        }
    }

    @Data
    public static class ContextConfig {
        private int recentRounds = 3;
        private int summaryRounds = 10;
        private int maxMessageLength = 500;
    }

    // ===== 便捷方法 =====

    /**
     * 根据意图获取 RAG 动态权重
     */
    public RagConfig.IntentWeight getIntentWeight(String intent) {
        if (intent == null || rag.intentWeights == null) {
            return new RagConfig.IntentWeight(0.6, 0.4);
        }
        return rag.intentWeights.getOrDefault(intent,
            rag.intentWeights.getOrDefault("default", new RagConfig.IntentWeight(0.6, 0.4)));
    }

    /**
     * 根据模式获取动态 temperature
     * 攻略模式(低温度，更精确) vs 闲聊模式(高温度，更创意)
     */
    public double getTemperatureForIntent(String intent) {
        return switch (intent != null ? intent : "") {
            case "greeting", "general" -> Math.min(openai.temperature * 2.5, 0.8);
            case "strategy", "damage" -> Math.max(openai.temperature * 0.5, 0.1);
            default -> openai.temperature;
        };
    }
}
