package com.suhash.observability.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.suhash.observability.api.InventoryResponse;
import com.suhash.observability.api.OrderRequest;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock InventoryClient inventoryClient;
    SimpleMeterRegistry meterRegistry;
    OrderService orderService;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        orderService = new OrderService(inventoryClient, meterRegistry);
    }

    @Test
    void acceptedOrderIncrementsCounterAndRecordsValue() {
        when(inventoryClient.check("SKU-1")).thenReturn(new InventoryResponse("SKU-1", true, 25));

        var response = orderService.placeOrder(
                new OrderRequest("cust-1", "SKU-1", 2, new BigDecimal("49.99")));

        assertThat(response.status()).isEqualTo("ACCEPTED");
        assertThat(meterRegistry.counter("orders.created", "status", "accepted").count()).isEqualTo(1.0);
        assertThat(meterRegistry.summary("orders.value").count()).isEqualTo(1);
        assertThat(meterRegistry.get("orders.inflight").gauge().value()).isZero();
    }

    @Test
    void outOfStockIncrementsRejectedCounterAndThrows() {
        when(inventoryClient.check("OUT-OF-STOCK"))
                .thenReturn(new InventoryResponse("OUT-OF-STOCK", false, 0));

        assertThatThrownBy(() -> orderService.placeOrder(
                new OrderRequest("cust-1", "OUT-OF-STOCK", 1, new BigDecimal("9.99"))))
                .isInstanceOf(OutOfStockException.class);

        assertThat(meterRegistry.counter("orders.created", "status", "rejected_out_of_stock").count())
                .isEqualTo(1.0);
    }
}
