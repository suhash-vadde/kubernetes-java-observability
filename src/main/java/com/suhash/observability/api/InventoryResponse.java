package com.suhash.observability.api;

public record InventoryResponse(String sku, boolean available, int stock) {}
