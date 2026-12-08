package com.example.voucher.adapter.mybatis;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** One row of the VOUCHER table. MyBatis fills the fields; the domain object never sees it. */
public class VoucherRow {
    public Long id;
    public String applicant;
    public LocalDate expenseDate;
    public String vendor;
    public String description;
    public String receiptKey;
    public String status;
    public String approver;
    public String rejectReason;
    public String postingError;
    public LocalDateTime submittedAt;
}
