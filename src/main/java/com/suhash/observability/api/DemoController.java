package com.suhash.observability.api;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Fault/latency injection for exercising dashboards and alerts locally.
 * Enabled only when app.demo.endpoints-enabled=true (docker-compose sets it;
 * the Helm chart defaults it to false). Never enable in a real production service.
 */
@RestController
@RequestMapping("/api/demo")
@ConditionalOnProperty(name = "app.demo.endpoints-enabled", havingValue = "true")
public class DemoController {

    private static final Logger log = LoggerFactory.getLogger(DemoController.class);

    @GetMapping("/latency")
    public Map<String, Object> latency(@RequestParam(defaultValue = "500") long ms)
            throws InterruptedException {
        long capped = Math.min(Math.max(ms, 0), 5_000);
        Thread.sleep(capped);
        log.info("Demo latency injected ms={}", capped);
        return Map.of("sleptMs", capped);
    }

    @GetMapping("/error")
    public Map<String, Object> error() {
        throw new IllegalStateException("Demo error injected to exercise error-rate alerts");
    }
}
