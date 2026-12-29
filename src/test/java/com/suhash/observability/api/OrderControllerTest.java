package com.suhash.observability.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.suhash.observability.service.OrderService;
import com.suhash.observability.service.OutOfStockException;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(OrderController.class)
class OrderControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean OrderService orderService;

    @Test
    void createOrderReturns201() throws Exception {
        when(orderService.placeOrder(any())).thenReturn(new OrderResponse(
                "order-1", "cust-1", "SKU-1", 1, new BigDecimal("10.00"), "ACCEPTED", Instant.now()));

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":"cust-1","sku":"SKU-1","quantity":1,"amount":10.00}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
    }

    @Test
    void outOfStockReturns409ProblemDetail() throws Exception {
        when(orderService.placeOrder(any()))
                .thenThrow(new OutOfStockException("SKU OUT-OF-STOCK is out of stock"));

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":"cust-1","sku":"OUT-OF-STOCK","quantity":1,"amount":10.00}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("SKU OUT-OF-STOCK is out of stock"));
    }

    @Test
    void invalidRequestReturns400() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":"","sku":"SKU-1","quantity":0,"amount":10.00}
                                """))
                .andExpect(status().isBadRequest());
    }
}
