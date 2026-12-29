package com.suhash.observability.config;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.observation.aop.ObservedAspect;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.autoconfigure.metrics.MeterRegistryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ObservabilityConfig {

    /** Enables @Observed: one annotation produces both a timer metric and a trace span. */
    @Bean
    ObservedAspect observedAspect(ObservationRegistry observationRegistry) {
        return new ObservedAspect(observationRegistry);
    }

    /**
     * Common low-cardinality tags on every meter. Deliberately no userId/orderId/sku tags:
     * high-cardinality tags explode Prometheus series count (see docs/observability-design.md).
     */
    @Bean
    MeterRegistryCustomizer<MeterRegistry> commonTags(
            @Value("${spring.application.name}") String application,
            AppProperties properties) {
        return registry -> registry.config().commonTags(
                "application", application,
                "environment", properties.environment());
    }
}
