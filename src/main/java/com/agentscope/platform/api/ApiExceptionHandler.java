package com.agentscope.platform.api;

import jakarta.validation.ConstraintViolationException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ApiRequestException.class)
    public ResponseEntity<DetailResponse> handleApiRequestException(
            ApiRequestException exception) {
        return ResponseEntity.status(exception.getStatus())
                .body(new DetailResponse(exception.getDetail()));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<DetailResponse> handleResourceNotFoundException(
            ResourceNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new DetailResponse(exception.getMessage()));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<DetailResponse> handleConstraintViolationException(
            ConstraintViolationException exception) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(new DetailResponse(exception.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<DetailResponse> handleMethodArgumentNotValidException(
            MethodArgumentNotValidException exception) {
        List<Map<String, Object>> errors = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> {
                    Map<String, Object> detail = new LinkedHashMap<>();
                    detail.put("type", error.getCode());
                    detail.put("loc", List.of("body", error.getField()));
                    detail.put("msg", error.getDefaultMessage());
                    return detail;
                })
                .toList();
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(new DetailResponse(errors));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<DetailResponse> handleHttpMessageNotReadableException() {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(new DetailResponse("Invalid request body"));
    }

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ResponseEntity<DetailResponse> handleUploadTooLarge() {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(new DetailResponse("Upload exceeds the 120 MB file or 128 MB request limit"));
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<DetailResponse> handleDataAccessException(DataAccessException exception) {
        LOGGER.error("Database operation failed", exception);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new DetailResponse("database unavailable"));
    }
}
