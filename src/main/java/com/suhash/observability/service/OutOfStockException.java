package com.suhash.observability.service;

public class OutOfStockException extends RuntimeException {
    public OutOfStockException(String message) { super(message); }
}
