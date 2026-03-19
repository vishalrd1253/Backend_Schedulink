package com.schedulink.exception;

import org.springframework.http.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(AppException.class)
    public ResponseEntity<ErrorResponse> handleApp(AppException ex) {
        return ResponseEntity.status(ex.getStatus())
                .body(ErrorResponse.of(ex.getMessage(), ex.getStatus()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = ex.getBindingResult().getFieldErrors().stream()
                .collect(Collectors.toMap(
                        FieldError::getField,
                        f -> f.getDefaultMessage() != null ? f.getDefaultMessage() : "Invalid value",
                        (a, b) -> a
                ));
        ErrorResponse resp = ErrorResponse.of("Validation failed", 400);
        resp.setDetails(errors);
        return ResponseEntity.badRequest().body(resp);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccess(AccessDeniedException ex) {
        return ResponseEntity.status(403)
                .body(ErrorResponse.of("Access denied", 403));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneral(Exception ex) {
        ex.printStackTrace();
        return ResponseEntity.status(500)
                .body(ErrorResponse.of("An unexpected error occurred", 500));
    }

    public static class ErrorResponse {
        private String message;
        private int status;
        private LocalDateTime timestamp;
        private Map<String, String> details;

        public static ErrorResponse of(String msg, int status) {
            ErrorResponse r = new ErrorResponse();
            r.message = msg;
            r.status = status;
            r.timestamp = LocalDateTime.now();
            return r;
        }

        public String getMessage()                          { return message; }
        public int getStatus()                              { return status; }
        public LocalDateTime getTimestamp()                 { return timestamp; }
        public Map<String, String> getDetails()             { return details; }
        public void setDetails(Map<String, String> details) { this.details = details; }
    }
}
