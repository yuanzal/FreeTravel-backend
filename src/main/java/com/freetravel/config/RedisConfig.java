package com.freetravel.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;

/**
 * Redis 可选：默认 local 可不连。真正启用缓存/限流时再打开 spring.data.redis。
 * 骨架阶段排除自动配置，避免未起 Redis 时启动失败。
 */
@Configuration
@ConditionalOnProperty(name = "freetravel.redis.enabled", havingValue = "true")
public class RedisConfig {
    // 启用后在此声明 RedisTemplate / StringRedisTemplate Bean
}
