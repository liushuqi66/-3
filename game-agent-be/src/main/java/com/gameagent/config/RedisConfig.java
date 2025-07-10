package com.gameagent.config;
import org.springframework.context.annotation.*;import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.*;
@Configuration
public class RedisConfig {
    @Bean
    public RedisTemplate<String,Object> redisTemplate(RedisConnectionFactory f){
        RedisTemplate<String,Object> t=new RedisTemplate<>();t.setConnectionFactory(f);
        t.setKeySerializer(new StringRedisSerializer());t.setValueSerializer(new GenericJackson2JsonRedisSerializer());
        t.afterPropertiesSet();return t;
    }
}
