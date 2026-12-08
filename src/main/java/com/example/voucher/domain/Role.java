package com.example.voucher.domain;

/**
 * Who may approve how much. The role comes in the request body only to keep this
 * sample small. A real system reads it from the login (SSO), never from the caller.
 */
public enum Role {
    EMPLOYEE(0L),
    TEAM_LEAD(1_000_000L),
    FINANCE_MANAGER(Long.MAX_VALUE);

    private final long approvalLimit;

    Role(long approvalLimit) {
        this.approvalLimit = approvalLimit;
    }

    public boolean canApprove(long amount) {
        return approvalLimit > 0 && amount <= approvalLimit;
    }
}
