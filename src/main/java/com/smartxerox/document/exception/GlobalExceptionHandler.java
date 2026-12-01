package com.smartxerox.document.exception;

import com.smartxerox.document.scanner.ScannerUnavailableException;
import com.smartxerox.document.service.DocumentAccessException;
import com.smartxerox.document.service.DocumentNotFoundException;
import com.smartxerox.document.service.InvalidDocumentException;
import com.smartxerox.document.storage.StorageException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import java.time.Instant;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(DocumentNotFoundException.class)
    ResponseEntity<ApiError> notFound(Exception e) { return error(HttpStatus.NOT_FOUND, e.getMessage()); }
    @ExceptionHandler(InvalidDocumentException.class)
    ResponseEntity<ApiError> invalid(Exception e) { return error(HttpStatus.BAD_REQUEST, e.getMessage()); }
    @ExceptionHandler(DocumentAccessException.class)
    ResponseEntity<ApiError> forbidden(Exception e) { return error(HttpStatus.FORBIDDEN, e.getMessage()); }
    @ExceptionHandler(ScannerUnavailableException.class)
    ResponseEntity<ApiError> scanner(Exception e) { return error(HttpStatus.SERVICE_UNAVAILABLE, "Malware scanning is unavailable. Upload rejected."); }
    @ExceptionHandler(StorageException.class)
    ResponseEntity<ApiError> storage(Exception e) { return error(HttpStatus.INTERNAL_SERVER_ERROR, "Document storage operation failed."); }
    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> unexpected(Exception e) { return error(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected server error."); }
    private ResponseEntity<ApiError> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new ApiError(Instant.now(), status.value(), status.getReasonPhrase(), message));
    }
}
