package com.suhash.observability;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Demo workload service whose real subject is observability:
 * metrics (Micrometer/Prometheus), traces (OpenTelemetry/OTLP) and
 * structured JSON logs correlated by traceId.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class ObservabilityApplication {
    public static void main(String[] args) {
        SpringApplication.run(ObservabilityApplication.class, args);
    }
}
