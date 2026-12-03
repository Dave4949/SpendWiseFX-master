package com.mycompany.spendwisefx;

import java.math.BigDecimal;
import java.time.YearMonth;

/** A spending cap for one calendar month. */
public class Budget {
    private final YearMonth month;
    private final BigDecimal limit;

    public Budget(YearMonth month, BigDecimal limit) {
        this.month = month;
        this.limit = limit;
    }

    public YearMonth getMonth() { return month; }
    public BigDecimal getLimit() { return limit; }
}
