package com.gameagent.config;
import org.springframework.beans.factory.annotation.Value;import org.springframework.context.annotation.*;import org.springframework.web.client.RestTemplate;
@Configuration
public class LLMConfig {
    @Bean public RestTemplate llmRestTemplate(){return new RestTemplate();}
}
