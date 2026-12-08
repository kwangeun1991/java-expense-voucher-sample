package com.example.voucher.domain;

/** Every failure the API can report. Each code has one HTTP status. */
public enum ErrorCode {
    INVALID_EXPENSE(400),
    INVALID_REQUEST(400),
    NOT_FOUND(404),
    SELF_APPROVAL(403),
    APPROVAL_LIMIT(403),
    ILLEGAL_TRANSITION(409),
    DUPLICATE_RECEIPT(409),
    LEDGER_UNAVAILABLE(503),
    OCR_UNAVAILABLE(503);

    private final int httpStatus;

    ErrorCode(int httpStatus) {
        this.httpStatus = httpStatus;
    }

    public int httpStatus() {
        return httpStatus;
    }
}
