package com.example.voucher.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * An expense voucher (경비전표). All business rules live here:
 * debit and credit must match, VAT must fit the supply amount, and the status
 * can only move along the allowed path.
 */
public final class Voucher {

    private Long id;
    private final String applicant;
    private final LocalDate expenseDate;
    private final String vendor;
    private final String description;
    private final String receiptKey;
    private final List<VoucherLine> lines;
    private final LocalDateTime submittedAt;
    private VoucherStatus status;
    private String approver;
    private String rejectReason;
    private String postingError;

    private Voucher(Long id, String applicant, LocalDate expenseDate, String vendor, String description,
                    String receiptKey, List<VoucherLine> lines, VoucherStatus status, String approver,
                    String rejectReason, String postingError, LocalDateTime submittedAt) {
        this.id = id;
        this.applicant = applicant;
        this.expenseDate = expenseDate;
        this.vendor = vendor;
        this.description = description;
        this.receiptKey = receiptKey;
        this.lines = List.copyOf(lines);
        this.status = status;
        this.approver = approver;
        this.rejectReason = rejectReason;
        this.postingError = postingError;
        this.submittedAt = submittedAt;
    }

    /** Builds a new voucher from an expense. Throws INVALID_EXPENSE when a rule is broken. */
    public static Voucher fromExpense(ExpenseRequest request, LocalDateTime now) {
        if (request == null) {
            throw invalid("expense is required");
        }
        String applicant = requireText(request.applicant(), "applicant");
        String vendor = requireText(request.vendor(), "vendor");
        String receiptNo = requireText(request.receiptNo(), "receiptNo");

        if (request.expenseDate() == null) {
            throw invalid("expenseDate is required");
        }
        if (request.expenseDate().isAfter(now.toLocalDate())) {
            throw invalid("expenseDate is in the future");
        }
        if (request.account() == null || request.account().type() != AccountType.EXPENSE) {
            throw invalid("account must be an expense account");
        }
        if (request.supplyAmount() <= 0) {
            throw invalid("supplyAmount must be greater than 0");
        }
        if (request.vatAmount() < 0) {
            throw invalid("vatAmount must not be negative");
        }
        if (!isValidVat(request.supplyAmount(), request.vatAmount())) {
            throw invalid("vatAmount must be 0 or about 10% of supplyAmount");
        }

        long total = request.supplyAmount() + request.vatAmount();
        List<VoucherLine> lines = new ArrayList<>();
        lines.add(new VoucherLine(request.account(), Side.DEBIT, request.supplyAmount()));
        if (request.vatAmount() > 0) {
            lines.add(new VoucherLine(Account.VAT_INPUT, Side.DEBIT, request.vatAmount()));
        }
        lines.add(new VoucherLine(Account.PAYABLE, Side.CREDIT, total));

        String description = request.description() == null ? "" : request.description().trim();
        String key = receiptKey(vendor, request.expenseDate(), total, receiptNo);

        Voucher voucher = new Voucher(null, applicant, request.expenseDate(), vendor, description, key,
                lines, VoucherStatus.SUBMITTED, null, null, null, now);
        voucher.assertBalanced();
        return voucher;
    }

    /** Rebuilds a voucher read from storage. No rules are checked: it was valid when saved. */
    public static Voucher restore(Long id, String applicant, LocalDate expenseDate, String vendor,
                                  String description, String receiptKey, List<VoucherLine> lines,
                                  VoucherStatus status, String approver, String rejectReason,
                                  String postingError, LocalDateTime submittedAt) {
        return new Voucher(id, applicant, expenseDate, vendor, description, receiptKey, lines, status,
                approver, rejectReason, postingError, submittedAt);
    }

    /** VAT is 0 (exempt) or 10% of the supply amount, within 1 won of rounding. */
    public static boolean isValidVat(long supplyAmount, long vatAmount) {
        return vatAmount == 0 || Math.abs(vatAmount - supplyAmount / 10) <= 1;
    }

    /** Same receipt, same key, even if spaces or letter case differ. */
    public static String receiptKey(String vendor, LocalDate date, long total, String receiptNo) {
        String normalizedVendor = vendor.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        String normalizedReceipt = receiptNo.trim().toLowerCase(Locale.ROOT);
        return normalizedVendor + "|" + date + "|" + total + "|" + normalizedReceipt;
    }

    // ---- state changes ----

    public void approve(String approverName, Role role) {
        checkApprover(approverName, role);
        moveTo(VoucherStatus.APPROVED);
        this.approver = approverName.trim();
    }

    public void reject(String approverName, Role role, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new VoucherException(ErrorCode.INVALID_REQUEST, "reject reason is required");
        }
        checkApprover(approverName, role);
        moveTo(VoucherStatus.REJECTED);
        this.approver = approverName.trim();
        this.rejectReason = reason.trim();
    }

    public void markPosted() {
        moveTo(VoucherStatus.POSTED);
        this.postingError = null;
    }

    public void markPostFailed(String error) {
        moveTo(VoucherStatus.POST_FAILED);
        this.postingError = error;
    }

    public void assignId(long newId) {
        if (this.id != null) {
            throw new IllegalStateException("id is already assigned");
        }
        this.id = newId;
    }

    // ---- reads ----

    public long totalAmount() {
        return sum(Side.CREDIT);
    }

    public Long id() {
        return id;
    }

    public String applicant() {
        return applicant;
    }

    public LocalDate expenseDate() {
        return expenseDate;
    }

    public String vendor() {
        return vendor;
    }

    public String description() {
        return description;
    }

    public String receiptKey() {
        return receiptKey;
    }

    public List<VoucherLine> lines() {
        return lines;
    }

    public VoucherStatus status() {
        return status;
    }

    public String approver() {
        return approver;
    }

    public String rejectReason() {
        return rejectReason;
    }

    public String postingError() {
        return postingError;
    }

    public LocalDateTime submittedAt() {
        return submittedAt;
    }

    // ---- helpers ----

    private void checkApprover(String name, Role role) {
        if (name == null || name.isBlank() || role == null) {
            throw new VoucherException(ErrorCode.INVALID_REQUEST, "approver and role are required");
        }
        if (name.trim().equalsIgnoreCase(applicant)) {
            throw new VoucherException(ErrorCode.SELF_APPROVAL, "applicants cannot approve their own voucher");
        }
        if (!role.canApprove(totalAmount())) {
            throw new VoucherException(ErrorCode.APPROVAL_LIMIT,
                    "role " + role + " cannot approve " + totalAmount() + " won");
        }
    }

    private void moveTo(VoucherStatus next) {
        if (!status.canMoveTo(next)) {
            throw new VoucherException(ErrorCode.ILLEGAL_TRANSITION,
                    "cannot move from " + status + " to " + next);
        }
        this.status = next;
    }

    private void assertBalanced() {
        if (sum(Side.DEBIT) != sum(Side.CREDIT)) {
            throw invalid("debit and credit do not match");
        }
    }

    private long sum(Side side) {
        return lines.stream().filter(line -> line.side() == side).mapToLong(VoucherLine::amount).sum();
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw invalid(field + " is required");
        }
        return value.trim();
    }

    private static VoucherException invalid(String message) {
        return new VoucherException(ErrorCode.INVALID_EXPENSE, message);
    }
}
