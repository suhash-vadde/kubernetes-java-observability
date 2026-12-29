package com.suhash.observability.health;

import com.suhash.observability.config.AppProperties;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Readiness contributor (component name "inventory", wired into the readiness
 * group in application.yml). Liveness must NOT depend on downstream systems —
 * a downstream outage would restart every pod and make things worse.
 *
 * Demo simplification: health is a config flag so you can flip readiness with
 * INVENTORY_HEALTHY=false and watch Kubernetes drain the pod. A real check
 * would call the dependency with a short timeout and cache the result, so
 * probes do not hammer the dependency.
 */
@Component("inventoryHealthIndicator")
public class InventoryHealthIndicator implements HealthIndicator {

    private final AppProperties properties;

    public InventoryHealthIndicator(AppProperties properties) {
        this.properties = properties;
    }

    @Override
    public Health health() {
        boolean healthy = properties.dependency().inventoryHealthy();
        Health.Builder builder = healthy ? Health.up() : Health.down();
        return builder
                .withDetail("dependency", "inventory")
                .withDetail("simulated", true)
                .build();
    }
}
