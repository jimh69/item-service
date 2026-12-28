package com.example.itemservice.config;

import io.github.resilience4j.bulkhead.BulkheadConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.retry.RetryConfig;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Resilience4j configuration for the Item Service.
 *
 * <p>Defines resilient configurations for circuit breakers, rate limiters,
 * retries, and bulkheads used by the service layer.</p>
 */
@Configuration
public class ResilienceConfig {

    /**
     * Circuit breaker configuration with sensible defaults.
     * Opens after 50\% failure rate over sliding window of 10 calls,
     * waits 5 seconds before attempting half-open state.
     *
     * @return configured CircuitBreakerConfig bean
     */
    @Bean
    public CircuitBreakerConfig circuitBreakerConfig() {
        return CircuitBreakerConfig.custom()
                .failureRateThreshold(50)
                .minimumNumberOfCalls(20)
                .slidingWindowSize(10)
                .waitDurationInOpenState(Duration.ofSeconds(5))
                .permittedNumberOfCallsInHalfOpenState(3)
                .build();
    }

    /**
     * Rate limiter configuration allowing up to 10 calls per second
     * with 100ms timeout for waiting threads.
     *
     * @return configured RateLimiterConfig bean
     */
    @Bean
    public RateLimiterConfig rateLimiterConfig() {
        return RateLimiterConfig.custom()
                .limitForPeriod(10)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(100))
                .build();
    }

    /**
     * Retry configuration with exponential backoff.
     * Retries up to 3 times starting at 200ms, doubling each attempt.
     *
     * @return configured RetryConfig bean
     */
    @Bean
    public RetryConfig retryConfig() {
        return RetryConfig.custom()
                .maxAttempts(3)
                .intervalFunction(IntervalFunction.ofExponentialBackoff(Duration.ofMillis(200), 2.0))
                .build();
    }

    /**
     * Bulkhead configuration limiting concurrent calls to 10
     * with 100ms max wait duration.
     *
     * @return configured BulkheadConfig bean
     */
    @Bean
    public BulkheadConfig bulkheadConfig() {
        return BulkheadConfig.custom()
                .maxConcurrentCalls(10)
                .maxWaitDuration(Duration.ofMillis(100))
                .build();
    }
}
