package com.smartxerox.document.scanner;

public class ScannerUnavailableException extends RuntimeException {
    public ScannerUnavailableException(String message, Throwable cause) { super(message, cause); }
    public ScannerUnavailableException(String message) { super(message); }
}
