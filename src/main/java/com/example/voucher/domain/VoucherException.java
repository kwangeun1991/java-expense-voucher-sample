package com.example.voucher.domain;

public class VoucherException extends RuntimeException {

    private final ErrorCode code;

    public VoucherException(ErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    public ErrorCode code() {
        return code;
    }
}
