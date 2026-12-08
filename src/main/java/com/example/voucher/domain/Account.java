package com.example.voucher.domain;

/** A small chart of accounts. The codes are sample values, not a real company's codes. */
public enum Account {
    TRAVEL("5201", "여비교통비", AccountType.EXPENSE),
    WELFARE("5202", "복리후생비", AccountType.EXPENSE),
    ENTERTAINMENT("5203", "접대비", AccountType.EXPENSE),
    SUPPLIES("5204", "소모품비", AccountType.EXPENSE),
    VAT_INPUT("1301", "부가세대급금", AccountType.ASSET),
    PAYABLE("2101", "미지급금", AccountType.LIABILITY);

    private final String code;
    private final String label;
    private final AccountType type;

    Account(String code, String label, AccountType type) {
        this.code = code;
        this.label = label;
        this.type = type;
    }

    public String code() {
        return code;
    }

    public String label() {
        return label;
    }

    public AccountType type() {
        return type;
    }
}
