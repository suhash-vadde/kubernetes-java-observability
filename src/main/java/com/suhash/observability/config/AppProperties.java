package com.suhash.observability.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Typed configuration; values are supplied per-environment via ConfigMap/Helm/env vars. */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String environment,
        long simulatedLatencyMs,
        Inventory inventory,
        Dependency dependency,
        Demo demo) {

    public record Inventory(String baseUrl) {}
    public record Dependency(boolean inventoryHealthy) {}
    public record Demo(boolean endpointsEnabled) {}
}
