package com.example.voucher.domain;

public record VoucherLine(Account account, Side side, long amount) {
}
