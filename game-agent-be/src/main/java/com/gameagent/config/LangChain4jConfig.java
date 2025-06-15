package com.gameagent.config;

import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.chat.StreamingChatLanguageModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import java.time.Duration;

/**
 * LangChain4j 配置类
 * 定义 ChatLanguageModel、EmbeddingModel 等 AI 模型 Bean
 */
@Configuration
public class LangChain4jConfig {

    @Value("${langchain4j.openai.api-key:demo}")
    private String apiKey;

    @Value("${langchain4j.openai.embedding-model:text-embedding-ada-002}")
    private String embeddingModelName;

    @Value("${langchain4j.openai.model:gpt-4o-mini}")
    private String chatModelName;

    @Value("${langchain4j.openai.base-url:}")
    private String baseUrl;

    @Value("${langchain4j.openai.temperature:0.3}")
    private Double temperature;

    @Value("${langchain4j.openai.max-tokens:2048}")
    private Integer maxTokens;

    @Bean
    public EmbeddingModel embeddingModel() {
        var builder = OpenAiEmbeddingModel.builder()
                .apiKey(apiKey)
                .modelName(embeddingModelName);
        if (StringUtils.hasText(baseUrl)) {
            builder.baseUrl(baseUrl);
        }
        return builder.build();
    }

    @Bean
    public ChatLanguageModel chatLanguageModel() {
        var builder = OpenAiChatModel.builder()
                .apiKey(apiKey)
                .modelName(chatModelName)
                .temperature(temperature)
                .maxTokens(maxTokens)
                .timeout(Duration.ofSeconds(120));
        if (StringUtils.hasText(baseUrl)) {
            builder.baseUrl(baseUrl);
        }
        return builder.build();
    }

    @Bean
    public StreamingChatLanguageModel streamingChatLanguageModel() {
        var builder = OpenAiStreamingChatModel.builder()
                .apiKey(apiKey)
                .modelName(chatModelName)
                .temperature(temperature)
                .maxTokens(maxTokens)
                .timeout(Duration.ofSeconds(120));
        if (StringUtils.hasText(baseUrl)) {
            builder.baseUrl(baseUrl);
        }
        return builder.build();
    }
}
