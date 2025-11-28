package com.study.leaderboard_service.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericToStringSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

@Configuration
public class RedisConfig {

    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);

        // 1. Key Serializer: Use String serializer for Redis keys (e.g., "leaderboard:1")
        template.setKeySerializer(new StringRedisSerializer());

        // 2. Hash Key Serializer: Also String
        template.setHashKeySerializer(new StringRedisSerializer());

        // 3. Value Serializer: Use GenericToStringSerializer for the ZSET member (userId/Long).
        // This ensures the Long ID is stored safely as a string in Redis while satisfying the Object generic type.
        template.setValueSerializer(new GenericToStringSerializer<>(Object.class));

        // 4. Hash Value Serializer: Also Generic
        template.setHashValueSerializer(new GenericToStringSerializer<>(Object.class));

        template.afterPropertiesSet();
        return template;
    }
}
