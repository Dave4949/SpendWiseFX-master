package com.mycompany.spendwisefx;

import java.math.BigDecimal;
import java.time.LocalDate;

public class Expense extends Transaction {
    public Expense(LocalDate date, BigDecimal amount, String category, String description) {
        super(date, amount, category, description);
    }

    @Override public String getType() { return "Expense"; }
    @Override public BigDecimal signedAmount() { return getAmount().negate(); }
}
