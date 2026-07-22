package com.gameagent.config;

import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.chat.StreamingChatLanguageModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import java.time.Duration;

/**
 * LangChain4j 配置类（支持环境变量动态调参）
 */
@Configuration
@RequiredArgsConstructor
public class LangChain4jConfig {

    private final LLMConfigProperties config;

    @Bean
    public EmbeddingModel embeddingModel() {
        var props = config.getOpenai();
        var builder = OpenAiEmbeddingModel.builder()
                .apiKey(props.getApiKey())
                .modelName(props.getEmbeddingModel());
        if (StringUtils.hasText(props.getBaseUrl())) {
            builder.baseUrl(props.getBaseUrl());
        }
        return builder.build();
    }

    @Bean
    public ChatLanguageModel chatLanguageModel() {
        var props = config.getOpenai();
        Duration timeout = parseTimeout(props.getTimeout());
        var builder = OpenAiChatModel.builder()
                .apiKey(props.getApiKey())
                .modelName(props.getModel())
                .temperature(props.getTemperature())
                .topP(props.getTopP())
                .maxTokens(props.getMaxTokens())
                .maxRetries(props.getMaxRetries())
                .timeout(timeout)
                .logRequests(props.isLogRequests())
                .logResponses(props.isLogRequests());
        if (StringUtils.hasText(props.getBaseUrl())) {
            builder.baseUrl(props.getBaseUrl());
        }
        return builder.build();
    }

    @Bean
    public StreamingChatLanguageModel streamingChatLanguageModel() {
        var props = config.getOpenai();
        Duration timeout = parseTimeout(props.getTimeout());
        var builder = OpenAiStreamingChatModel.builder()
                .apiKey(props.getApiKey())
                .modelName(props.getModel())
                .temperature(props.getTemperature())
                .topP(props.getTopP())
                .maxTokens(props.getMaxTokens())
                .timeout(timeout)
                .logRequests(props.isLogRequests())
                .logResponses(props.isLogRequests());
        if (StringUtils.hasText(props.getBaseUrl())) {
            builder.baseUrl(props.getBaseUrl());
        }
        return builder.build();
    }

    private Duration parseTimeout(String timeout) {
        if (timeout == null) return Duration.ofSeconds(120);
        String t = timeout.toLowerCase().trim();
        try {
            if (t.endsWith("s") || t.endsWith("秒")) {
                return Duration.ofSeconds(Long.parseLong(t.replaceAll("[^0-9]", "")));
            } else if (t.endsWith("m") || t.endsWith("分")) {
                return Duration.ofMinutes(Long.parseLong(t.replaceAll("[^0-9]", "")));
            }
        } catch (NumberFormatException ignored) {}
        return Duration.ofSeconds(120);
    }
}
