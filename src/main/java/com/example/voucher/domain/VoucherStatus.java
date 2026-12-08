package com.example.voucher.domain;

/**
 * SUBMITTED -> APPROVED -> POSTED
 *           -> REJECTED
 * APPROVED / POST_FAILED -> POSTED or POST_FAILED (posting can be retried)
 */
public enum VoucherStatus {
    SUBMITTED,
    APPROVED,
    REJECTED,
    POSTED,
    POST_FAILED;

    public boolean canMoveTo(VoucherStatus next) {
        return switch (this) {
            case SUBMITTED -> next == APPROVED || next == REJECTED;
            case APPROVED, POST_FAILED -> next == POSTED || next == POST_FAILED;
            case REJECTED, POSTED -> false;
        };
    }
}
