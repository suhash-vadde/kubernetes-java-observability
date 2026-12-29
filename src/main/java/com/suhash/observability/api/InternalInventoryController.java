package com.suhash.observability.api;

import com.suhash.observability.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Simulated downstream inventory service, hosted in the same process so the demo
 * runs with one container. OrderService calls it over HTTP via RestClient, so the
 * trace shows a real client span + server span with propagated trace context.
 * In production this would be a separate service; the instrumentation is identical.
 */
@RestController
@RequestMapping("/api/internal/inventory")
public class InternalInventoryController {

    private static final Logger log = LoggerFactory.getLogger(InternalInventoryController.class);
    private final AppProperties properties;

    public InternalInventoryController(AppProperties properties) {
        this.properties = properties;
    }

    @GetMapping("/{sku}")
    public InventoryResponse inventory(@PathVariable String sku) throws InterruptedException {
        if (properties.simulatedLatencyMs() > 0) {
            Thread.sleep(properties.simulatedLatencyMs());
        }
        boolean available = !"OUT-OF-STOCK".equalsIgnoreCase(sku);
        log.debug("Inventory lookup sku={} available={}", sku, available);
        return new InventoryResponse(sku, available, available ? 25 : 0);
    }
}
