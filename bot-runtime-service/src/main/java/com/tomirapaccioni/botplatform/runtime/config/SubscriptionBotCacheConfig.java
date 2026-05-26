package com.tomirapaccioni.botplatform.runtime.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.tomirapaccioni.botplatform.runtime.domain.bot.Bot;
import com.tomirapaccioni.botplatform.runtime.domain.subscription.Subscription;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Caché Caffeine para getActiveSubscription, canProcessMessage y getBotById
 * con TTL configurable. Reduce latencia y carga en subscription-service y bot-catalog-service.
 */
@Configuration
@ConditionalOnProperty(name = "app.cache.enabled", havingValue = "true", matchIfMissing = true)
public class SubscriptionBotCacheConfig {

    @Bean
    public Cache<Long, Optional<Subscription>> subscriptionCache(
            @Value("${app.cache.subscription-ttl-secs:60}") int ttlSecs,
            @Value("${app.cache.subscription-max-size:10000}") int maxSize) {
        if (ttlSecs <= 0) {
            return Caffeine.newBuilder().maximumSize(0).build();
        }
        return Caffeine.newBuilder()
                .expireAfterWrite(ttlSecs, TimeUnit.SECONDS)
                .maximumSize(maxSize)
                .build();
    }

    @Bean
    public Cache<Long, Boolean> canProcessMessageCache(
            @Value("${app.cache.subscription-ttl-secs:60}") int ttlSecs,
            @Value("${app.cache.subscription-max-size:10000}") int maxSize) {
        if (ttlSecs <= 0) {
            return Caffeine.newBuilder().maximumSize(0).build();
        }
        return Caffeine.newBuilder()
                .expireAfterWrite(ttlSecs, TimeUnit.SECONDS)
                .maximumSize(maxSize)
                .build();
    }

    @Bean
    public Cache<String, Optional<Bot>> botCache(
            @Value("${app.cache.bot-ttl-secs:60}") int ttlSecs,
            @Value("${app.cache.bot-max-size:5000}") int maxSize) {
        if (ttlSecs <= 0) {
            return Caffeine.newBuilder().maximumSize(0).build();
        }
        return Caffeine.newBuilder()
                .expireAfterWrite(ttlSecs, TimeUnit.SECONDS)
                .maximumSize(maxSize)
                .build();
    }
}
