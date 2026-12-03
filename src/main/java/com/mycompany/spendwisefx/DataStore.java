package com.mycompany.spendwisefx;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

/** Holds all transactions and budgets, answers aggregate questions, and saves to disk. */
public class DataStore {
    private final List<Transaction> transactions = new ArrayList<>();
    private final Map<YearMonth, Budget> budgets = new TreeMap<>();
    private final Path file = Paths.get(System.getProperty("user.home"), ".spendwise", "spendwise-fx-data.txt");

    public DataStore() {
        load();
    }

    // ---------- changes ----------
    public void add(Transaction t) {
        transactions.add(t);
        save();
    }

    public void remove(Transaction t) {
        transactions.remove(t);
        save();
    }

    public void setBudget(YearMonth ym, BigDecimal limit) {
        budgets.put(ym, new Budget(ym, limit));
        save();
    }

    // ---------- queries ----------
    public List<Transaction> all() {
        List<Transaction> copy = new ArrayList<>(transactions);
        copy.sort(Comparator.comparing(Transaction::getDate).reversed());
        return copy;
    }

    public boolean isEmpty() { return transactions.isEmpty(); }

    public BigDecimal getBudget(YearMonth ym) {
        Budget b = budgets.get(ym);
        return b == null ? BigDecimal.ZERO : b.getLimit();
    }

    public BigDecimal total(boolean income) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Transaction t : transactions) {
            if ((t instanceof Income) == income) sum = sum.add(t.getAmount());
        }
        return sum;
    }

    public BigDecimal balance() {
        return total(true).subtract(total(false));
    }

    public List<Transaction> ofType(boolean income) {
        List<Transaction> out = new ArrayList<>();
        for (Transaction t : transactions) {
            if ((t instanceof Income) == income) out.add(t);
        }
        return out;
    }

    public List<Transaction> expensesIn(YearMonth ym) {
        List<Transaction> out = new ArrayList<>();
        for (Transaction t : transactions) {
            if (t instanceof Expense && YearMonth.from(t.getDate()).equals(ym)) out.add(t);
        }
        return out;
    }

    public BigDecimal monthSpent(YearMonth ym) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Transaction t : expensesIn(ym)) sum = sum.add(t.getAmount());
        return sum;
    }

    public Map<String, BigDecimal> byCategory(List<Transaction> list) {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        for (Transaction t : list) map.merge(t.getCategory(), t.getAmount(), BigDecimal::add);
        return map;
    }

    public Map<YearMonth, BigDecimal> byMonth(boolean income) {
        Map<YearMonth, BigDecimal> map = new TreeMap<>();
        for (Transaction t : ofType(income)) map.merge(YearMonth.from(t.getDate()), t.getAmount(), BigDecimal::add);
        return map;
    }

    /** Net change per day (income minus expenses), sorted by date. */
    public TreeMap<LocalDate, BigDecimal> netByDay() {
        TreeMap<LocalDate, BigDecimal> map = new TreeMap<>();
        for (Transaction t : transactions) map.merge(t.getDate(), t.signedAmount(), BigDecimal::add);
        return map;
    }

    public YearMonth earliestMonth() {
        YearMonth min = null;
        for (Transaction t : transactions) {
            YearMonth ym = YearMonth.from(t.getDate());
            if (min == null || ym.isBefore(min)) min = ym;
        }
        return min;
    }

    // ---------- persistence ----------
    private static String clean(String s) {
        return s == null ? "" : s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }

    private void save() {
        try {
            Files.createDirectories(file.getParent());
            List<String> lines = new ArrayList<>();
            for (Transaction t : transactions) {
                lines.add(String.join("\t", "TX", t.getType().toUpperCase(), t.getDate().toString(),
                        t.getAmount().toPlainString(), clean(t.getCategory()), clean(t.getDescription())));
            }
            for (Budget b : budgets.values()) {
                lines.add(String.join("\t", "BUDGET", b.getMonth().toString(), b.getLimit().toPlainString()));
            }
            Files.write(file, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("Could not save data: " + e.getMessage());
        }
    }

    private void load() {
        if (!Files.exists(file)) return;
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String[] p = line.split("\t", -1);
                try {
                    if (p[0].equals("TX") && p.length >= 6) {
                        LocalDate d = LocalDate.parse(p[2]);
                        BigDecimal amt = new BigDecimal(p[3]);
                        transactions.add(p[1].equals("INCOME")
                                ? new Income(d, amt, p[4], p[5])
                                : new Expense(d, amt, p[4], p[5]));
                    } else if (p[0].equals("BUDGET") && p.length >= 3) {
                        YearMonth ym = YearMonth.parse(p[1]);
                        budgets.put(ym, new Budget(ym, new BigDecimal(p[2])));
                    }
                } catch (RuntimeException bad) {
                    // skip a damaged line, keep loading the rest
                }
            }
        } catch (IOException e) {
            System.err.println("Could not read data: " + e.getMessage());
        }
    }
}
