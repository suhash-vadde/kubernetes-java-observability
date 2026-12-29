package com.suhash.observability.health;

import static org.assertj.core.api.Assertions.assertThat;

import com.suhash.observability.config.AppProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.health.Status;

class InventoryHealthIndicatorTest {

    private AppProperties props(boolean healthy) {
        return new AppProperties("test", 0,
                new AppProperties.Inventory("http://localhost:8080"),
                new AppProperties.Dependency(healthy),
                new AppProperties.Demo(false));
    }

    @Test
    void upWhenDependencyHealthy() {
        assertThat(new InventoryHealthIndicator(props(true)).health().getStatus())
                .isEqualTo(Status.UP);
    }

    @Test
    void downWhenDependencyUnhealthySoReadinessFailsButLivenessDoesNot() {
        assertThat(new InventoryHealthIndicator(props(false)).health().getStatus())
                .isEqualTo(Status.DOWN);
    }
}
