package com.mycompany.spendwisefx;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Base class for every money movement. Income and Expense extend it. */
public abstract class Transaction {
    private final LocalDate date;
    private final BigDecimal amount;
    private final String category;
    private final String description;

    protected Transaction(LocalDate date, BigDecimal amount, String category, String description) {
        this.date = date;
        this.amount = amount;
        this.category = category;
        this.description = description;
    }

    public LocalDate getDate() { return date; }
    public BigDecimal getAmount() { return amount; }
    public String getCategory() { return category; }
    public String getDescription() { return description; }

    /** "Income" or "Expense". */
    public abstract String getType();

    /** Positive for income, negative for expense. */
    public abstract BigDecimal signedAmount();
}
