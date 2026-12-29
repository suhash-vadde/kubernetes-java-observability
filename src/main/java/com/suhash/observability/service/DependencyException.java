package com.suhash.observability.service;

public class DependencyException extends RuntimeException {
    public DependencyException(String message) { super(message); }
    public DependencyException(String message, Throwable cause) { super(message, cause); }
}
