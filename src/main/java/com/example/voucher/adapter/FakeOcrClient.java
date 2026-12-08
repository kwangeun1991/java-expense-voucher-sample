package com.example.voucher.adapter;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import org.springframework.stereotype.Component;

import com.example.voucher.port.OcrResult;
import com.example.voucher.port.OcrUnavailableException;
import com.example.voucher.port.ReceiptOcrClient;

/**
 * Stand-in for an OCR service, so the sample runs without any image or key.
 * It reads the "image" as text: vendor|date|total|vat|confidence
 * (for example: CU 편의점|2026-12-01|11000|1000|0.95).
 * The text OCR_DOWN simulates an outage.
 */
@Component
public class FakeOcrClient implements ReceiptOcrClient {

    @Override
    public OcrResult read(byte[] image) {
        String text = new String(image, StandardCharsets.UTF_8).trim();
        if (text.equals("OCR_DOWN")) {
            throw new OcrUnavailableException("OCR service is down");
        }

        String[] parts = text.split("\\|", -1);
        if (parts.length != 5) {
            return new OcrResult(null, null, null, null, 0.0);
        }
        return new OcrResult(
                blankToNull(parts[0]),
                parseDate(parts[1]),
                parseLong(parts[2]),
                parseLong(parts[3]),
                parseDouble(parts[4]));
    }

    private static String blankToNull(String value) {
        return value.isBlank() ? null : value.trim();
    }

    private static LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value.trim());
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static Long parseLong(String value) {
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static double parseDouble(String value) {
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }
}
