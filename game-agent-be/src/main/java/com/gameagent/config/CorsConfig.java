package com.gameagent.config;
import org.springframework.context.annotation.*;import org.springframework.web.cors.*;import org.springframework.web.filter.CorsFilter;
import java.util.Arrays;
@Configuration
public class CorsConfig {
    @Bean
    public CorsFilter corsFilter(){
        CorsConfiguration c=new CorsConfiguration();
        c.setAllowCredentials(true);c.setAllowedOriginPatterns(Arrays.asList("*"));
        c.setAllowedHeaders(Arrays.asList("*"));c.setAllowedMethods(Arrays.asList("GET","POST","PUT","DELETE","OPTIONS"));
        UrlBasedCorsConfigurationSource s=new UrlBasedCorsConfigurationSource();s.registerCorsConfiguration("/**",c);
        return new CorsFilter(s);
    }
}
