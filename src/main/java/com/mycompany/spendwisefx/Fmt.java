package com.mycompany.spendwisefx;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Small formatting helpers shared by the UI classes. */
public final class Fmt {
    public static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MM/dd/yyyy");
    public static final DateTimeFormatter MONTH_LONG = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US);
    public static final DateTimeFormatter MONTH_SHORT = DateTimeFormatter.ofPattern("MMM yyyy", Locale.US);

    private Fmt() { }

    public static String money(BigDecimal v) {
        return NumberFormat.getCurrencyInstance(Locale.US).format(v);
    }

    public static String money(double v) {
        return NumberFormat.getCurrencyInstance(Locale.US).format(v);
    }

    public static String month(YearMonth ym) {
        return ym.format(MONTH_LONG);
    }
}
