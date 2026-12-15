package com.iran.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.iran.family.FamilyDtos.GraphResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.cache.support.NoOpCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;

import java.time.Duration;

/**
 * Caches the family tree response (GET /families/{id}/graph), the most-read endpoint.
 *
 *   CACHE_MODE=local  Caffeine in this JVM (default, nothing to run). Fine for one instance.
 *   CACHE_MODE=redis  shared by all instances; survives restarts. Needs REDIS_URL.
 *   CACHE_MODE=none   off (for debugging, or to compare latency).
 *
 * Entries are evicted after a change commits (GraphCacheEvictor); the TTL is only a safety net.
 * A cache must never take the API down, so cache errors (Redis unreachable) are logged and the
 * request falls through to the database.
 */
@Configuration
@EnableCaching
public class CacheConfig implements CachingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(CacheConfig.class);
    public static final String GRAPH = "familyGraph";
    static final Duration TTL = Duration.ofMinutes(30);

    @Value("${iran.cache:local}")
    private String mode;

    private final ObjectProvider<RedisConnectionFactory> redis;
    private final ObjectMapper json;

    public CacheConfig(ObjectProvider<RedisConnectionFactory> redis, ObjectMapper json) {
        this.redis = redis;
        this.json = json;
    }

    @Bean
    @Override
    public CacheManager cacheManager() {
        return switch (mode) {
            case "redis" -> {
                // Typed serializer: the JSON holds no Java class names, so the stored data stays
                // readable and a class rename can't turn cached bytes into an exploit.
                var values = new Jackson2JsonRedisSerializer<>(json, GraphResponse.class);
                var graph = RedisCacheConfiguration.defaultCacheConfig()
                        .entryTtl(TTL)
                        .prefixCacheNameWith("iran:")
                        .serializeValuesWith(SerializationPair.fromSerializer(values));
                yield RedisCacheManager.builder(redis.getObject()).withCacheConfiguration(GRAPH, graph).build();
            }
            case "none" -> new NoOpCacheManager();
            default -> {
                var m = new CaffeineCacheManager(GRAPH);
                m.setCaffeine(Caffeine.newBuilder().maximumSize(500).expireAfterWrite(TTL).recordStats());
                yield m;
            }
        };
    }

    @Override
    public CacheErrorHandler errorHandler() {
        return new CacheErrorHandler() {
            @Override
            public void handleCacheGetError(RuntimeException e, Cache cache, Object key) {
                log.warn("Cache read failed ({}), using the database: {}", cache.getName(), e.getMessage());
            }

            @Override
            public void handleCachePutError(RuntimeException e, Cache cache, Object key, Object value) {
                log.warn("Cache write failed ({}): {}", cache.getName(), e.getMessage());
            }

            @Override
            public void handleCacheEvictError(RuntimeException e, Cache cache, Object key) {
                log.error("Cache evict failed ({} {}): entry may be stale until its TTL", cache.getName(), key, e);
            }

            @Override
            public void handleCacheClearError(RuntimeException e, Cache cache) {
                log.error("Cache clear failed ({})", cache.getName(), e);
            }
        };
    }
}
