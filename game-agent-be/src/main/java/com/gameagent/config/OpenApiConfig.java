package com.gameagent.config;
import io.swagger.v3.oas.models.OpenAPI;import io.swagger.v3.oas.models.info.*;
import org.springframework.context.annotation.*;@Configuration
public class OpenApiConfig {
    @Bean public OpenAPI openAPI(){return new OpenAPI().info(new Info().title("Game AI Agent API").version("1.0.0"));}
}
