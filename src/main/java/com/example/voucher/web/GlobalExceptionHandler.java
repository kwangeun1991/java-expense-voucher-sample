package com.example.voucher.web;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.example.voucher.domain.ErrorCode;
import com.example.voucher.domain.VoucherException;

/** One place that turns failures into {"code": ..., "message": ...}. */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(VoucherException.class)
    public ResponseEntity<Map<String, String>> handle(VoucherException e) {
        return ResponseEntity.status(e.code().httpStatus())
                .body(Map.of("code", e.code().name(), "message", e.getMessage()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> handleUnreadable(HttpMessageNotReadableException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("code", ErrorCode.INVALID_REQUEST.name(),
                        "message", "request body is missing or invalid"));
    }
}
