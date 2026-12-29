package com.example.itemservice.controller;

import com.example.itemservice.model.Item;
import com.example.itemservice.service.ItemService;
import io.github.resilience4j.bulkhead.Bulkhead;
import io.github.resilience4j.bulkhead.BulkheadConfig;
import io.github.resilience4j.bulkhead.BulkheadFullException;
import io.github.resilience4j.bulkhead.BulkheadRegistry;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verifies that the Resilience4j annotations on {@link ItemController} are active
 * and that rate limiting, bulkheading, circuit breaking and retrying work as configured.
 */
@SpringBootTest(classes = ItemControllerResilienceTest.TestApplication.class, properties = {
        "spring.cloud.config.enabled=false",
        "spring.cloud.bootstrap.enabled=false",
        "spring.main.web-application-type=none",
        "spring.datasource.url=jdbc:h2:mem:testdb",
        "spring.datasource.driverClassName=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=password",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.generate-ddl=true",
        "spring.jpa.show-sql=false"
})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ItemControllerResilienceTest {

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import(ItemController.class)
    static class TestApplication {
    }

    private static final String RATE_LIMITER = "itemServiceRL";
    private static final String BULKHEAD = "itemServiceBH";
    private static final String CIRCUIT_BREAKER = "itemServiceCB";
    private static final String RETRY = "itemServiceRetry";

    @Autowired
    private ItemController itemController;

    @Autowired
    private RateLimiterRegistry rateLimiterRegistry;

    @Autowired
    private BulkheadRegistry bulkheadRegistry;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @Autowired
    private RetryRegistry retryRegistry;

    @MockitoBean
    private ItemService itemService;

    private RateLimiterConfig configuredRateLimiterConfig;
    private BulkheadConfig configuredBulkheadConfig;
    private CircuitBreakerConfig configuredCircuitBreakerConfig;
    private RetryConfig configuredRetryConfig;

    @BeforeAll
    void captureConfiguredInstances() {
        // Capture the instances created from application.yml before any test replaces them.
        configuredRateLimiterConfig = rateLimiterRegistry.rateLimiter(RATE_LIMITER).getRateLimiterConfig();
        configuredBulkheadConfig = bulkheadRegistry.bulkhead(BULKHEAD).getBulkheadConfig();
        configuredCircuitBreakerConfig = circuitBreakerRegistry.circuitBreaker(CIRCUIT_BREAKER).getCircuitBreakerConfig();
        configuredRetryConfig = retryRegistry.retry(RETRY).getRetryConfig();
    }

    @BeforeEach
    void resetResilienceInstances() {
        // Relax all protections so each test only exercises the one under test.
        rateLimiterRegistry.replace(RATE_LIMITER, RateLimiter.of(RATE_LIMITER,
                RateLimiterConfig.custom()
                        .limitForPeriod(1000)
                        .limitRefreshPeriod(Duration.ofHours(1))
                        .timeoutDuration(Duration.ZERO)
                        .build()));

        bulkheadRegistry.replace(BULKHEAD, Bulkhead.of(BULKHEAD,
                BulkheadConfig.custom()
                        .maxConcurrentCalls(100)
                        .maxWaitDuration(Duration.ZERO)
                        .build()));

        circuitBreakerRegistry.replace(CIRCUIT_BREAKER, CircuitBreaker.of(CIRCUIT_BREAKER,
                CircuitBreakerConfig.custom()
                        .slidingWindowSize(1000)
                        .minimumNumberOfCalls(1000)
                        .failureRateThreshold(100)
                        .waitDurationInOpenState(Duration.ofSeconds(60))
                        .build()));

        retryRegistry.replace(RETRY, Retry.of(RETRY,
                RetryConfig.custom()
                        .maxAttempts(1)
                        .waitDuration(Duration.ofMillis(10))
                        .build()));
    }

    @Test
    void controllerAnnotationsReferenceConfiguredInstancesAndDefaults() {
        assertThat(ItemController.class.getAnnotation(io.github.resilience4j.ratelimiter.annotation.RateLimiter.class).name())
                .isEqualTo(RATE_LIMITER);
        assertThat(ItemController.class.getAnnotation(io.github.resilience4j.bulkhead.annotation.Bulkhead.class).name())
                .isEqualTo(BULKHEAD);
        assertThat(ItemController.class.getAnnotation(io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker.class).name())
                .isEqualTo(CIRCUIT_BREAKER);
        assertThat(ItemController.class.getAnnotation(io.github.resilience4j.retry.annotation.Retry.class).name())
                .isEqualTo(RETRY);

        assertThat(configuredRateLimiterConfig.getLimitForPeriod()).isEqualTo(10);
        assertThat(configuredRateLimiterConfig.getLimitRefreshPeriod()).isEqualTo(Duration.ofSeconds(1));
        assertThat(configuredRateLimiterConfig.getTimeoutDuration()).isEqualTo(Duration.ofMillis(100));

        assertThat(configuredBulkheadConfig.getMaxConcurrentCalls()).isEqualTo(10);
        assertThat(configuredBulkheadConfig.getMaxWaitDuration()).isEqualTo(Duration.ofMillis(100));

        assertThat(configuredCircuitBreakerConfig.getSlidingWindowSize()).isEqualTo(10);
        assertThat(configuredCircuitBreakerConfig.getMinimumNumberOfCalls()).isEqualTo(20);
        assertThat(configuredCircuitBreakerConfig.getFailureRateThreshold()).isEqualTo(50f);
        assertThat(configuredCircuitBreakerConfig.getWaitIntervalFunctionInOpenState().apply(1)).isEqualTo(5000L);
        assertThat(configuredCircuitBreakerConfig.getPermittedNumberOfCallsInHalfOpenState()).isEqualTo(3);

        assertThat(configuredRetryConfig.getMaxAttempts()).isEqualTo(3);
    }

    @Test
    void rateLimiter_ShouldRejectRequestsBeyondConfiguredLimit() {
        rateLimiterRegistry.replace(RATE_LIMITER, RateLimiter.of(RATE_LIMITER,
                RateLimiterConfig.custom()
                        .limitForPeriod(2)
                        .limitRefreshPeriod(Duration.ofMinutes(1))
                        .timeoutDuration(Duration.ZERO)
                        .build()));
        when(itemService.searchItems("test")).thenReturn(List.of());

        ResponseEntity<List<Item>> first = itemController.searchItems("test");
        ResponseEntity<List<Item>> second = itemController.searchItems("test");
        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThatThrownBy(() -> itemController.searchItems("test"))
                .isInstanceOf(RequestNotPermitted.class);

        verify(itemService, times(2)).searchItems("test");
    }

    @Test
    void bulkhead_ShouldRejectConcurrentRequestWhenLimitReached() throws Exception {
        bulkheadRegistry.replace(BULKHEAD, Bulkhead.of(BULKHEAD,
                BulkheadConfig.custom()
                        .maxConcurrentCalls(1)
                        .maxWaitDuration(Duration.ZERO)
                        .build()));

        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        when(itemService.searchItems("test")).thenAnswer(invocation -> {
            entered.countDown();
            if (!release.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting to release bulkhead test");
            }
            return List.of();
        });

        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            Future<ResponseEntity<List<Item>>> first =
                    executor.submit(() -> itemController.searchItems("test"));
            assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();

            assertThatThrownBy(() -> itemController.searchItems("test"))
                    .isInstanceOf(BulkheadFullException.class);

            release.countDown();
            assertThat(first.get(5, TimeUnit.SECONDS).getStatusCode()).isEqualTo(HttpStatus.OK);
        } finally {
            release.countDown();
            executor.shutdownNow();
        }

        verify(itemService, times(1)).searchItems("test");
    }

    @Test
    void circuitBreaker_ShouldOpenAfterFailureThresholdAndBlockFurtherCalls() {
        circuitBreakerRegistry.replace(CIRCUIT_BREAKER, CircuitBreaker.of(CIRCUIT_BREAKER,
                CircuitBreakerConfig.custom()
                        .slidingWindowSize(2)
                        .minimumNumberOfCalls(2)
                        .failureRateThreshold(50)
                        .waitDurationInOpenState(Duration.ofSeconds(60))
                        .build()));
        when(itemService.searchItems("test")).thenThrow(new RuntimeException("boom"));

        assertThatThrownBy(() -> itemController.searchItems("test"))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> itemController.searchItems("test"))
                .isInstanceOf(RuntimeException.class);

        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(CIRCUIT_BREAKER);
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        assertThatThrownBy(() -> itemController.searchItems("test"))
                .isInstanceOf(CallNotPermittedException.class);

        verify(itemService, times(2)).searchItems("test");
    }

    @Test
    void retry_ShouldRetryTransientFailuresUntilSuccessful() {
        retryRegistry.replace(RETRY, Retry.of(RETRY,
                RetryConfig.custom()
                        .maxAttempts(3)
                        .waitDuration(Duration.ofMillis(10))
                        .build()));

        Item item = Item.builder()
                .id(UUID.randomUUID())
                .description("Test Item")
                .weight(1.0)
                .volume(1.0)
                .upc("A1B2C3D4E5F6")
                .build();
        when(itemService.searchItems("test"))
                .thenThrow(new RuntimeException("transient 1"))
                .thenThrow(new RuntimeException("transient 2"))
                .thenReturn(List.of(item));

        ResponseEntity<List<Item>> response = itemController.searchItems("test");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactly(item);
        verify(itemService, times(3)).searchItems("test");
        assertThat(retryRegistry.retry(RETRY).getMetrics().getNumberOfSuccessfulCallsWithRetryAttempt())
                .isEqualTo(1);
    }
}
