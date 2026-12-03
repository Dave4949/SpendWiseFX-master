package com.mycompany.spendwisefx;

import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Consumer;

/** Builds the pop-up chart windows opened from the dashboard cards and the history button. */
public final class ChartWindow {
    private static final String GREEN = "#16a34a";
    private static final String RED = "#dc2626";
    private static final String BLUE = "#2563eb";
    private static final String PURPLE = "#7c3aed";
    private static final String GRAY = "#64748b";

    private ChartWindow() { }

    // =====================================================================
    //  Public windows
    // =====================================================================

    public static void income(Stage owner, DataStore store) {
        List<Transaction> list = store.ofType(true);
        VBox body = new VBox(18);
        if (list.isEmpty()) {
            body.getChildren().add(empty("No income recorded yet. Add some income to see your charts."));
        } else {
            body.getChildren().addAll(
                    statRow(
                            stat("Total Income", Fmt.money(store.total(true)), GREEN),
                            stat("Entries", String.valueOf(list.size()), GRAY),
                            stat("Average Entry", Fmt.money(average(list)), BLUE),
                            stat("Largest Entry", Fmt.money(largest(list)), PURPLE)),
                    twoColumns(
                            card(pie("Income by Category", store.byCategory(list), "palette-pie", true)),
                            card(bars("Income by Month", "green-chart", new String[]{"Income"},
                                    List.of(store.byMonth(true))))));
        }
        open(owner, "Income Overview", "Where your money comes from", body);
    }

    public static void expenses(Stage owner, DataStore store) {
        List<Transaction> list = store.ofType(false);
        VBox body = new VBox(18);
        if (list.isEmpty()) {
            body.getChildren().add(empty("No expenses recorded yet. Add an expense to see your charts."));
        } else {
            body.getChildren().addAll(
                    statRow(
                            stat("Total Expenses", Fmt.money(store.total(false)), RED),
                            stat("Entries", String.valueOf(list.size()), GRAY),
                            stat("Average Entry", Fmt.money(average(list)), BLUE),
                            stat("Largest Entry", Fmt.money(largest(list)), PURPLE)),
                    twoColumns(
                            card(pie("Spending by Category", store.byCategory(list), "palette-pie", true)),
                            card(bars("Expenses by Month", "red-chart", new String[]{"Expenses"},
                                    List.of(store.byMonth(false))))));
        }
        open(owner, "Expense Overview", "Where your money goes", body);
    }

    public static void balance(Stage owner, DataStore store) {
        VBox body = new VBox(18);
        if (store.isEmpty()) {
            body.getChildren().add(empty("No transactions yet. Add income and expenses to see your balance."));
        } else {
            BigDecimal inc = store.total(true);
            BigDecimal bal = store.balance();
            String rate = inc.signum() == 0 ? "n/a"
                    : bal.multiply(BigDecimal.valueOf(100)).divide(inc, 0, RoundingMode.HALF_UP) + "%";
            body.getChildren().addAll(
                    statRow(
                            stat("Total Income", Fmt.money(inc), GREEN),
                            stat("Total Expenses", Fmt.money(store.total(false)), RED),
                            stat("Remaining Balance", Fmt.money(bal), bal.signum() >= 0 ? BLUE : RED),
                            stat("Savings Rate", rate, PURPLE)),
                    twoColumns(
                            card(bars("Income vs Expenses by Month", "ie-chart", new String[]{"Income", "Expenses"},
                                    List.of(store.byMonth(true), store.byMonth(false)))),
                            card(balanceLine(store))));
        }
        open(owner, "Balance Overview", "How your balance has changed over time", body);
    }

    public static void budget(Stage owner, DataStore store, YearMonth ym) {
        BigDecimal limit = store.getBudget(ym);
        BigDecimal spent = store.monthSpent(ym);
        boolean hasBudget = limit.signum() > 0;
        BigDecimal remaining = limit.subtract(spent);
        boolean over = hasBudget && remaining.signum() < 0;

        VBox body = new VBox(18);
        String statusColor = !hasBudget ? GRAY : over ? RED : (spent.doubleValue() / limit.doubleValue() >= 0.75 ? "#d97706" : GREEN);
        String pct = hasBudget
                ? spent.multiply(BigDecimal.valueOf(100)).divide(limit, 0, RoundingMode.HALF_UP) + "%" : "n/a";

        body.getChildren().add(statRow(
                stat("Monthly Budget", hasBudget ? Fmt.money(limit) : "Not set", PURPLE),
                stat("Spent", Fmt.money(spent), RED),
                stat(over ? "Over Budget By" : "Remaining", hasBudget ? Fmt.money(remaining.abs()) : "n/a", statusColor),
                stat("Budget Used", pct, statusColor)));

        if (hasBudget) {
            ProgressBar bar = new ProgressBar(Math.min(1.0, spent.doubleValue() / limit.doubleValue()));
            bar.setMaxWidth(Double.MAX_VALUE);
            bar.setPrefHeight(22);
            bar.setStyle("-fx-accent: " + statusColor + ";");
            Label msg = new Label(over
                    ? "You are over budget by " + Fmt.money(remaining.abs()) + " this month."
                    : "You can still spend " + Fmt.money(remaining) + " this month.");
            msg.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: " + statusColor + ";");
            VBox progress = new VBox(8, bar, msg);
            progress.getStyleClass().add("chart-card");
            body.getChildren().add(progress);
        } else {
            body.getChildren().add(banner("No budget is set for " + Fmt.month(ym)
                    + ". Use \"Set Budget\" on the main window to track your progress."));
        }

        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        List<Transaction> monthExpenses = store.expensesIn(ym);
        if (monthExpenses.isEmpty() && !hasBudget) {
            body.getChildren().add(empty("No spending recorded in " + Fmt.month(ym) + " yet."));
        } else {
            Node left;
            if (hasBudget) {
                Map<String, BigDecimal> split = new LinkedHashMap<>();
                if (over) {
                    split.put("Within budget", limit);
                    split.put("Over budget", remaining.abs());
                } else {
                    split.put("Spent", spent);
                    split.put("Remaining", remaining);
                }
                left = pie("Budget Usage", split, over ? "over-pie" : "budget-pie", false);
            } else {
                left = pie("Spending by Category", store.byCategory(monthExpenses), "palette-pie", true);
            }
            Tab progressTab = new Tab("Budget Progress", twoColumns(card(left), card(dailySpending(store, ym, limit))));
            tabs.getTabs().add(progressTab);
            if (!monthExpenses.isEmpty()) {
                Tab cat = new Tab("Spending by Category",
                        twoColumns(card(pie("Spending by Category", store.byCategory(monthExpenses), "palette-pie", true)),
                                card(categoryBars(store.byCategory(monthExpenses)))));
                tabs.getTabs().add(cat);
            }
            body.getChildren().add(tabs);
        }
        open(owner, "Budget - " + Fmt.month(ym), "Spending against your monthly budget", body);
    }

    public static void history(Stage owner, DataStore store) {
        VBox body = new VBox(18);
        if (store.isEmpty()) {
            body.getChildren().add(empty("No transactions yet. Add some to see your history charts."));
        } else {
            body.getChildren().add(statRow(
                    stat("Transactions", String.valueOf(store.all().size()), GRAY),
                    stat("Total Income", Fmt.money(store.total(true)), GREEN),
                    stat("Total Expenses", Fmt.money(store.total(false)), RED),
                    stat("Balance", Fmt.money(store.balance()), store.balance().signum() >= 0 ? BLUE : RED)));

            TabPane tabs = new TabPane();
            tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
            tabs.getTabs().add(new Tab("Monthly Overview", wrap(card(
                    bars("Income vs Expenses by Month", "ie-chart", new String[]{"Income", "Expenses"},
                            List.of(store.byMonth(true), store.byMonth(false)))))));
            tabs.getTabs().add(new Tab("Balance Trend", wrap(card(balanceLine(store)))));

            List<Transaction> inc = store.ofType(true);
            List<Transaction> exp = store.ofType(false);
            Node a = inc.isEmpty() ? empty("No income yet") : card(pie("Income by Category", store.byCategory(inc), "palette-pie", true));
            Node b = exp.isEmpty() ? empty("No expenses yet") : card(pie("Spending by Category", store.byCategory(exp), "palette-pie", true));
            tabs.getTabs().add(new Tab("Categories", twoColumns(a, b)));
            body.getChildren().add(tabs);
        }
        open(owner, "Transaction History Charts", "Your full activity at a glance", body);
    }

    // =====================================================================
    //  Window + layout helpers
    // =====================================================================

    private static void open(Stage owner, String title, String subtitle, Node body) {
        Label t = new Label(title);
        t.getStyleClass().add("win-title");
        Label s = new Label(subtitle);
        s.getStyleClass().add("win-subtitle");
        VBox head = new VBox(2, t, s);

        VBox root = new VBox(18, head, body);
        root.setPadding(new Insets(22));
        root.getStyleClass().add("root-box");

        ScrollPane sp = new ScrollPane(root);
        sp.setFitToWidth(true);
        sp.getStyleClass().add("main-scroll");

        Stage st = new Stage();
        if (owner != null) st.initOwner(owner);
        st.setTitle("SpendWise - " + title);
        Scene scene = new Scene(sp, 1080, 720);
        scene.getStylesheets().add(ChartWindow.class.getResource("/styles.css").toExternalForm());
        st.setScene(scene);
        st.show();
    }

    private static HBox statRow(Node... tiles) {
        HBox row = new HBox(14, tiles);
        for (Node n : tiles) HBox.setHgrow(n, Priority.ALWAYS);
        return row;
    }

    private static VBox stat(String name, String value, String color) {
        Label n = new Label(name);
        n.getStyleClass().add("stat-name");
        Label v = new Label(value);
        v.getStyleClass().add("stat-value");
        v.setStyle("-fx-text-fill: " + color + ";");
        VBox box = new VBox(4, n, v);
        box.getStyleClass().add("stat-tile");
        box.setAlignment(Pos.CENTER_LEFT);
        box.setMaxWidth(Double.MAX_VALUE);
        box.setPrefWidth(200);
        return box;
    }

    private static GridPane twoColumns(Node left, Node right) {
        GridPane g = new GridPane();
        g.setHgap(16);
        ColumnConstraints c = new ColumnConstraints();
        c.setPercentWidth(50);
        g.getColumnConstraints().addAll(c, c);
        g.add(left, 0, 0);
        g.add(right, 1, 0);
        return g;
    }

    private static Node wrap(Node n) {
        VBox b = new VBox(n);
        b.setPadding(new Insets(12, 0, 0, 0));
        return b;
    }

    private static VBox card(Node chart) {
        VBox box = new VBox(chart);
        box.getStyleClass().add("chart-card");
        if (chart instanceof Region r) r.setPrefHeight(420);
        return box;
    }

    private static Label empty(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("empty-note");
        l.setWrapText(true);
        l.setMaxWidth(Double.MAX_VALUE);
        l.setAlignment(Pos.CENTER);
        return l;
    }

    private static Label banner(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("banner-note");
        l.setWrapText(true);
        l.setMaxWidth(Double.MAX_VALUE);
        return l;
    }

    private static double average(List<Transaction> list) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Transaction t : list) sum = sum.add(t.getAmount());
        return sum.doubleValue() / list.size();
    }

    private static double largest(List<Transaction> list) {
        double max = 0;
        for (Transaction t : list) max = Math.max(max, t.getAmount().doubleValue());
        return max;
    }

    // =====================================================================
    //  Chart builders
    // =====================================================================

    /** Runs the action as soon as a chart node exists (nodes are created lazily by JavaFX). */
    private static void withNode(ReadOnlyObjectProperty<Node> prop, Consumer<Node> action) {
        if (prop.get() != null) {
            action.accept(prop.get());
        } else {
            prop.addListener((o, a, n) -> { if (n != null) action.accept(n); });
        }
    }

    private static NumberAxis moneyAxis(String label) {
        NumberAxis axis = new NumberAxis();
        axis.setLabel(label);
        axis.setTickLabelFormatter(new StringConverter<Number>() {
            @Override public String toString(Number n) {
                double v = n.doubleValue();
                return (Math.abs(v) < 10 && v != Math.rint(v)) ? String.format("$%.2f", v) : String.format("$%,.0f", v);
            }
            @Override public Number fromString(String s) { return null; }
        });
        return axis;
    }

    /** Pie chart. With group=true slices are sorted and anything beyond 7 is merged into "Other". */
    private static PieChart pie(String title, Map<String, BigDecimal> data, String styleClass, boolean group) {
        List<Map.Entry<String, BigDecimal>> entries = new ArrayList<>(data.entrySet());
        if (group) entries.sort((a, b) -> b.getValue().compareTo(a.getValue()));

        List<Map.Entry<String, BigDecimal>> shown = new ArrayList<>();
        BigDecimal other = BigDecimal.ZERO;
        for (int i = 0; i < entries.size(); i++) {
            if (!group || entries.size() <= 8 || i < 7) shown.add(entries.get(i));
            else other = other.add(entries.get(i).getValue());
        }
        if (other.signum() > 0) shown.add(Map.entry("Other", other));

        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<String, BigDecimal> e : shown) total = total.add(e.getValue());

        ObservableList<PieChart.Data> items = FXCollections.observableArrayList();
        for (Map.Entry<String, BigDecimal> e : shown) {
            if (e.getValue().signum() <= 0) continue;
            double pct = total.signum() == 0 ? 0 : e.getValue().doubleValue() * 100 / total.doubleValue();
            String name = String.format("%s  -  %s  (%.0f%%)", e.getKey(), Fmt.money(e.getValue()), pct);
            items.add(new PieChart.Data(name, e.getValue().doubleValue()));
        }

        PieChart chart = new PieChart(items);
        chart.setTitle(title);
        chart.setLabelsVisible(false);
        chart.setLegendSide(Side.BOTTOM);
        chart.setStartAngle(90);
        chart.getStyleClass().add(styleClass);
        for (PieChart.Data d : items) {
            withNode(d.nodeProperty(), n -> Tooltip.install(n, new Tooltip(d.getName())));
        }
        return chart;
    }

    /** All months from the first to the last key (gaps filled), limited to the latest 12. */
    private static List<YearMonth> monthRange(List<Map<YearMonth, BigDecimal>> maps) {
        YearMonth min = null, max = null;
        for (Map<YearMonth, BigDecimal> m : maps) {
            for (YearMonth ym : m.keySet()) {
                if (min == null || ym.isBefore(min)) min = ym;
                if (max == null || ym.isAfter(max)) max = ym;
            }
        }
        List<YearMonth> out = new ArrayList<>();
        if (min == null) return out;
        for (YearMonth ym = min; !ym.isAfter(max); ym = ym.plusMonths(1)) out.add(ym);
        return out.size() > 12 ? out.subList(out.size() - 12, out.size()) : out;
    }

    private static BarChart<String, Number> bars(String title, String styleClass, String[] names,
                                                 List<Map<YearMonth, BigDecimal>> maps) {
        CategoryAxis x = new CategoryAxis();
        NumberAxis y = moneyAxis("Amount");
        BarChart<String, Number> chart = new BarChart<>(x, y);
        chart.setTitle(title);
        chart.setAnimated(false);
        chart.setLegendVisible(names.length > 1);
        chart.setLegendSide(Side.BOTTOM);
        chart.setCategoryGap(18);
        chart.setBarGap(3);
        chart.getStyleClass().add(styleClass);

        List<YearMonth> months = monthRange(maps);
        for (int i = 0; i < names.length; i++) {
            XYChart.Series<String, Number> s = new XYChart.Series<>();
            s.setName(names[i]);
            for (YearMonth ym : months) {
                BigDecimal v = maps.get(i).getOrDefault(ym, BigDecimal.ZERO);
                XYChart.Data<String, Number> d = new XYChart.Data<>(ym.format(Fmt.MONTH_SHORT), v.doubleValue());
                String tip = names[i] + " - " + ym.format(Fmt.MONTH_SHORT) + ": " + Fmt.money(v);
                withNode(d.nodeProperty(), n -> Tooltip.install(n, new Tooltip(tip)));
                s.getData().add(d);
            }
            chart.getData().add(s);
        }
        return chart;
    }

    private static BarChart<String, Number> categoryBars(Map<String, BigDecimal> data) {
        CategoryAxis x = new CategoryAxis();
        NumberAxis y = moneyAxis("Spent");
        BarChart<String, Number> chart = new BarChart<>(x, y);
        chart.setTitle("Spending by Category");
        chart.setAnimated(false);
        chart.setLegendVisible(false);
        chart.setCategoryGap(18);
        chart.getStyleClass().add("red-chart");
        XYChart.Series<String, Number> s = new XYChart.Series<>();
        s.setName("Spent");
        List<Map.Entry<String, BigDecimal>> entries = new ArrayList<>(data.entrySet());
        entries.sort((a, b) -> b.getValue().compareTo(a.getValue()));
        for (Map.Entry<String, BigDecimal> e : entries) {
            XYChart.Data<String, Number> d = new XYChart.Data<>(e.getKey(), e.getValue().doubleValue());
            String tip = e.getKey() + ": " + Fmt.money(e.getValue());
            withNode(d.nodeProperty(), n -> Tooltip.install(n, new Tooltip(tip)));
            s.getData().add(d);
        }
        chart.getData().add(s);
        return chart;
    }

    /** Running balance (income minus expenses) after each day that has activity. */
    private static LineChart<String, Number> balanceLine(DataStore store) {
        TreeMap<LocalDate, BigDecimal> net = store.netByDay();
        DateTimeFormatter f = DateTimeFormatter.ofPattern("MM/dd/yy");

        List<Map.Entry<LocalDate, Double>> points = new ArrayList<>();
        BigDecimal run = BigDecimal.ZERO;
        for (Map.Entry<LocalDate, BigDecimal> e : net.entrySet()) {
            run = run.add(e.getValue());
            points.add(Map.entry(e.getKey(), run.doubleValue()));
        }
        if (points.size() > 60) points = points.subList(points.size() - 60, points.size());

        CategoryAxis x = new CategoryAxis();
        NumberAxis y = moneyAxis("Balance");
        LineChart<String, Number> chart = new LineChart<>(x, y);
        chart.setTitle("Balance Over Time");
        chart.setAnimated(false);
        chart.setLegendVisible(false);
        chart.getStyleClass().add("blue-chart");

        XYChart.Series<String, Number> s = new XYChart.Series<>();
        s.setName("Balance");
        for (Map.Entry<LocalDate, Double> p : points) {
            XYChart.Data<String, Number> d = new XYChart.Data<>(p.getKey().format(f), p.getValue());
            String tip = p.getKey().format(Fmt.DATE) + "\nBalance: " + Fmt.money(p.getValue());
            withNode(d.nodeProperty(), n -> Tooltip.install(n, new Tooltip(tip)));
            s.getData().add(d);
        }
        chart.getData().add(s);
        return chart;
    }

    /** Cumulative spending through the month, with the budget limit as a dashed line. */
    private static LineChart<Number, Number> dailySpending(DataStore store, YearMonth ym, BigDecimal limit) {
        int days = ym.lengthOfMonth();
        double[] perDay = new double[days + 1];
        int maxTxDay = 0;
        for (Transaction t : store.expensesIn(ym)) {
            int d = t.getDate().getDayOfMonth();
            perDay[d] += t.getAmount().doubleValue();
            maxTxDay = Math.max(maxTxDay, d);
        }
        YearMonth now = YearMonth.now();
        int last;
        if (ym.equals(now)) last = Math.max(LocalDate.now().getDayOfMonth(), maxTxDay);
        else if (ym.isBefore(now)) last = days;
        else last = maxTxDay;

        NumberAxis x = new NumberAxis(1, days, Math.max(1, days / 10));
        x.setAutoRanging(false);
        x.setLabel("Day of month");
        NumberAxis y = moneyAxis("Cumulative spending");
        y.setForceZeroInRange(true);

        LineChart<Number, Number> chart = new LineChart<>(x, y);
        chart.setTitle("Spending Through " + Fmt.month(ym));
        chart.setAnimated(false);
        chart.setCreateSymbols(false);
        chart.setLegendSide(Side.BOTTOM);
        chart.getStyleClass().add("budget-chart");

        XYChart.Series<Number, Number> spent = new XYChart.Series<>();
        spent.setName("Spent so far");
        double run = 0;
        for (int d = 1; d <= last; d++) {
            run += perDay[d];
            spent.getData().add(new XYChart.Data<>(d, run));
        }
        chart.getData().add(spent);

        if (limit.signum() > 0) {
            XYChart.Series<Number, Number> cap = new XYChart.Series<>();
            cap.setName("Budget limit");
            cap.getData().add(new XYChart.Data<>(1, limit.doubleValue()));
            cap.getData().add(new XYChart.Data<>(days, limit.doubleValue()));
            chart.getData().add(cap);
        }
        return chart;
    }
}
