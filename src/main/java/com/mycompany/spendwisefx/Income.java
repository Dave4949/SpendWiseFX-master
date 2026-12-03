package com.mycompany.spendwisefx;

import java.math.BigDecimal;
import java.time.LocalDate;

public class Income extends Transaction {
    public Income(LocalDate date, BigDecimal amount, String category, String description) {
        super(date, amount, category, description);
    }

    @Override public String getType() { return "Income"; }
    @Override public BigDecimal signedAmount() { return getAmount(); }
}
