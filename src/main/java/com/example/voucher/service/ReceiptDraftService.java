package com.example.voucher.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.example.voucher.domain.ErrorCode;
import com.example.voucher.domain.Voucher;
import com.example.voucher.domain.VoucherException;
import com.example.voucher.port.OcrResult;
import com.example.voucher.port.OcrUnavailableException;
import com.example.voucher.port.ReceiptOcrClient;

/** Turns an OCR result into an expense draft and says what a person must check. */
@Service
public class ReceiptDraftService {

    static final double MIN_CONFIDENCE = 0.8;

    private final ReceiptOcrClient ocr;

    public ReceiptDraftService(ReceiptOcrClient ocr) {
        this.ocr = ocr;
    }

    public ExpenseDraft draft(byte[] image) {
        if (image == null || image.length == 0) {
            throw new VoucherException(ErrorCode.INVALID_REQUEST, "receipt image is empty");
        }

        OcrResult result;
        try {
            result = ocr.read(image);
        } catch (OcrUnavailableException e) {
            throw new VoucherException(ErrorCode.OCR_UNAVAILABLE, "OCR service is unavailable");
        }

        List<String> reasons = new ArrayList<>();
        if (result.vendor() == null || result.vendor().isBlank()) {
            reasons.add("vendor is missing");
        }
        if (result.date() == null) {
            reasons.add("date is missing");
        }
        if (result.totalAmount() == null) {
            reasons.add("total amount is missing");
        }
        if (result.confidence() < MIN_CONFIDENCE) {
            reasons.add("OCR confidence is low");
        }

        Long supply = null;
        if (result.totalAmount() != null && result.vatAmount() != null) {
            supply = result.totalAmount() - result.vatAmount();
            if (supply <= 0 || !Voucher.isValidVat(supply, result.vatAmount())) {
                reasons.add("VAT does not match the supply amount");
            }
        } else if (result.totalAmount() != null) {
            reasons.add("VAT is missing");
        }

        return new ExpenseDraft(result.vendor(), result.date(), supply, result.vatAmount(),
                result.totalAmount(), !reasons.isEmpty(), List.copyOf(reasons));
    }
}
