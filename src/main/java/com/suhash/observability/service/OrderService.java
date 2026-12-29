package com.suhash.observability.service;

import com.suhash.observability.api.InventoryResponse;
import com.suhash.observability.api.OrderRequest;
import com.suhash.observability.api.OrderResponse;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.annotation.Observed;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Business service instrumented three ways, on purpose:
 *  - @Observed  -> timer metric + trace span from one annotation
 *  - Counter / DistributionSummary / Gauge -> business metrics for the dashboard
 *  - structured log lines -> correlated by traceId in MDC
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final InventoryClient inventoryClient;
    private final MeterRegistry meterRegistry;
    private final DistributionSummary orderValue;
    private final AtomicInteger ordersInFlight = new AtomicInteger();

    public OrderService(InventoryClient inventoryClient, MeterRegistry meterRegistry) {
        this.inventoryClient = inventoryClient;
        this.meterRegistry = meterRegistry;
        this.orderValue = DistributionSummary.builder("orders.value")
                .description("Value of accepted orders")
                .baseUnit("USD")
                .register(meterRegistry);
        Gauge.builder("orders.inflight", ordersInFlight, AtomicInteger::get)
                .description("Orders currently being processed")
                .register(meterRegistry);
    }

    @Observed(name = "orders.place", contextualName = "place-order",
            lowCardinalityKeyValues = {"operation", "place-order"})
    public OrderResponse placeOrder(OrderRequest request) {
        ordersInFlight.incrementAndGet();
        try {
            InventoryResponse inventory = inventoryClient.check(request.sku());
            if (!inventory.available()) {
                ordersCounter("rejected_out_of_stock").increment();
                throw new OutOfStockException("SKU " + request.sku() + " is out of stock");
            }
            OrderResponse response = new OrderResponse(
                    UUID.randomUUID().toString(), request.customerId(), request.sku(),
                    request.quantity(), request.amount(), "ACCEPTED", Instant.now());
            ordersCounter("accepted").increment();
            orderValue.record(request.amount().doubleValue());
            // customerId/sku belong in logs and span attributes, NOT metric tags (cardinality).
            log.info("Order accepted orderId={} customerId={} sku={} quantity={} amount={}",
                    response.orderId(), request.customerId(), request.sku(),
                    request.quantity(), request.amount());
            return response;
        } finally {
            ordersInFlight.decrementAndGet();
        }
    }

    public InventoryResponse checkInventory(String sku) {
        return inventoryClient.check(sku);
    }

    private Counter ordersCounter(String status) {
        return Counter.builder("orders.created")
                .description("Orders by outcome")
                .tag("status", status)
                .register(meterRegistry);
    }
}
