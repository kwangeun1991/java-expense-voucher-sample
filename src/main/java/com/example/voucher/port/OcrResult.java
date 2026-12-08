package com.example.voucher.port;

import java.time.LocalDate;

/** What the OCR service read. Any field can be null when it could not be read. */
public record OcrResult(String vendor, LocalDate date, Long totalAmount, Long vatAmount, double confidence) {
}
