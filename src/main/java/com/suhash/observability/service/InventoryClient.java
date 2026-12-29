package com.suhash.observability.service;

import com.suhash.observability.api.InventoryResponse;
import com.suhash.observability.config.AppProperties;
import io.micrometer.observation.annotation.Observed;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Downstream HTTP call. The auto-configured RestClient.Builder is instrumented by
 * Micrometer Observation, so the W3C traceparent header is propagated automatically
 * and a client span is created — no manual header handling.
 */
@Component
public class InventoryClient {

    private static final Logger log = LoggerFactory.getLogger(InventoryClient.class);
    private final RestClient restClient;

    public InventoryClient(RestClient.Builder builder, AppProperties properties) {
        this.restClient = builder.baseUrl(properties.inventory().baseUrl()).build();
    }

    @Observed(name = "inventory.check", contextualName = "check-inventory",
            lowCardinalityKeyValues = {"dependency", "inventory"})
    public InventoryResponse check(String sku) {
        try {
            InventoryResponse response = restClient.get()
                    .uri("/api/internal/inventory/{sku}", sku)
                    .retrieve()
                    .body(InventoryResponse.class);
            if (response == null) {
                throw new DependencyException("Empty inventory response for sku " + sku);
            }
            return response;
        } catch (RestClientException ex) {
            log.warn("Inventory call failed sku={} error={}", sku, ex.getMessage());
            throw new DependencyException("Inventory call failed for sku " + sku, ex);
        }
    }
}
