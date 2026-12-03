package com.mycompany.spendwisefx;

import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import javafx.beans.property.SimpleStringProperty;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;

/** SpendWise dashboard. Click a summary card or the history button to see charts. */
public class App extends Application {

    private static final DateTimeFormatter DATE_INPUT =
            DateTimeFormatter.ofPattern("MM/dd/uuuu").withResolverStyle(ResolverStyle.STRICT);
    private static final String GREEN = "#16a34a";
    private static final String RED = "#ef4444";
    private static final String BLUE = "#2f80ed";
    private static final String PURPLE = "#7c3aed";

    private final DataStore store = new DataStore();
    private Stage stage;

    private final Label incomeVal = new Label();
    private final Label expenseVal = new Label();
    private final Label balanceVal = new Label();
    private final Label budgetVal = new Label();

    private final TextField amountField = new TextField();
    private final TextField dateField = new TextField();
    private final CheckBox todayBox = new CheckBox("Use today's date");
    private final TextField descField = new TextField();
    private final ComboBox<String> categoryBox = new ComboBox<>();
    private final Label formMsg = new Label();

    private final ComboBox<YearMonth> monthBox = new ComboBox<>();
    private final TextField budgetField = new TextField();
    private final Label budgetSummary = new Label();
    private final ProgressBar budgetBar = new ProgressBar(0);
    private final Label budgetMsg = new Label();
    private boolean updatingMonths = false;

    private final TableView<Transaction> table = new TableView<>();

    @Override
    public void start(Stage primaryStage) {
        stage = primaryStage;

        VBox root = new VBox(18);
        root.setPadding(new Insets(20, 26, 26, 26));
        root.getStyleClass().add("root-box");
        root.getChildren().addAll(buildHeader(), buildSummary(), buildMiddle(), buildHistory());

        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("main-scroll");

        Scene scene = new Scene(scroll, 1100, 880);
        scene.getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());

        stage.setTitle("SpendWise - Personal Finance Tracker");
        stage.setMinWidth(900);
        stage.setMinHeight(600);
        stage.setScene(scene);
        stage.show();

        ensureMonths();
        monthBox.setValue(YearMonth.now());
        refresh();
    }

    // =====================================================================
    //  Layout
    // =====================================================================

    private Node buildHeader() {
        Label title = new Label("SpendWise");
        title.getStyleClass().add("app-title");
        Label sub = new Label("Personal Finance Tracker");
        sub.getStyleClass().add("app-subtitle");
        VBox box = new VBox(0, title, sub);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private Node buildSummary() {
        HBox row = new HBox(16,
                summaryCard("\u2191", "Total Income", incomeVal, GREEN, () -> ChartWindow.income(stage, store)),
                summaryCard("\u2193", "Total Expenses", expenseVal, RED, () -> ChartWindow.expenses(stage, store)),
                summaryCard("$", "Remaining Balance", balanceVal, BLUE, () -> ChartWindow.balance(stage, store)),
                summaryCard("\u25A6", "Monthly Budget", budgetVal, PURPLE,
                        () -> ChartWindow.budget(stage, store, selectedMonth())));
        row.getStyleClass().add("summary-panel");
        return row;
    }

    private VBox summaryCard(String icon, String name, Label value, String color, Runnable onClick) {
        Label ic = new Label(icon);
        ic.getStyleClass().add("icon-circle");
        ic.setStyle("-fx-background-color: " + color + ";");
        Label n = new Label(name);
        n.getStyleClass().add("card-name");
        value.getStyleClass().add("card-value");
        value.setStyle("-fx-text-fill: " + color + ";");
        Label hint = new Label("Click to view chart \u203A");
        hint.getStyleClass().add("card-hint");

        VBox box = new VBox(6, ic, n, value, hint);
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("summary-card");
        box.setCursor(Cursor.HAND);
        box.setOnMouseClicked(e -> onClick.run());
        box.setPrefWidth(220);
        box.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    private Node buildMiddle() {
        GridPane grid = new GridPane();
        grid.setHgap(18);
        ColumnConstraints left = new ColumnConstraints();
        left.setPercentWidth(60);
        ColumnConstraints right = new ColumnConstraints();
        right.setPercentWidth(40);
        grid.getColumnConstraints().addAll(left, right);
        RowConstraints rc = new RowConstraints();
        rc.setVgrow(Priority.ALWAYS);
        grid.getRowConstraints().add(rc);
        VBox form = buildForm();
        VBox budget = buildBudgetPanel();
        form.setMaxHeight(Double.MAX_VALUE);
        budget.setMaxHeight(Double.MAX_VALUE);
        grid.add(form, 0, 0);
        grid.add(budget, 1, 0);
        return grid;
    }

    private VBox panel(String title, Node... body) {
        Label t = new Label(title);
        t.getStyleClass().add("panel-title");
        HBox header = new HBox(t);
        header.getStyleClass().add("panel-header");
        VBox content = new VBox(12, body);
        content.getStyleClass().add("panel-body");
        VBox box = new VBox(header, content);
        box.getStyleClass().add("panel");
        return box;
    }

    private Label formLabel(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("form-label");
        return l;
    }

    private VBox buildForm() {
        amountField.setPromptText("Enter amount");
        dateField.setPromptText("MM/DD/YYYY");
        descField.setPromptText("Enter description");

        categoryBox.setEditable(true);
        categoryBox.setPromptText("Enter or choose a category");
        categoryBox.getItems().addAll("Salary", "Freelance", "Food", "Rent", "Transport", "Shopping",
                "Bills", "Entertainment", "Health", "Other");
        categoryBox.setMaxWidth(Double.MAX_VALUE);

        todayBox.setSelected(true);
        dateField.setText(LocalDate.now().format(DATE_INPUT));
        dateField.setDisable(true);
        todayBox.selectedProperty().addListener((o, was, is) -> {
            dateField.setDisable(is);
            if (is) dateField.setText(LocalDate.now().format(DATE_INPUT));
        });

        HBox dateRow = new HBox(12, dateField, todayBox);
        dateRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(dateField, Priority.ALWAYS);

        GridPane form = new GridPane();
        form.setHgap(16);
        form.setVgap(12);
        ColumnConstraints c0 = new ColumnConstraints();
        c0.setMinWidth(90);
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setHgrow(Priority.ALWAYS);
        form.getColumnConstraints().addAll(c0, c1);
        form.addRow(0, formLabel("Amount:"), amountField);
        form.addRow(1, formLabel("Date:"), dateRow);
        form.addRow(2, formLabel("Description:"), descField);
        form.addRow(3, formLabel("Category:"), categoryBox);
        amountField.setMaxWidth(Double.MAX_VALUE);
        descField.setMaxWidth(Double.MAX_VALUE);

        Button addIncome = new Button("+   Add Income");
        addIncome.getStyleClass().add("btn-income");
        addIncome.setOnAction(e -> addTransaction(true));
        Button addExpense = new Button("\u2212   Add Expense");
        addExpense.getStyleClass().add("btn-expense");
        addExpense.setOnAction(e -> addTransaction(false));
        HBox buttons = new HBox(14, addIncome, addExpense);
        HBox.setHgrow(addIncome, Priority.ALWAYS);
        HBox.setHgrow(addExpense, Priority.ALWAYS);
        addIncome.setMaxWidth(Double.MAX_VALUE);
        addExpense.setMaxWidth(Double.MAX_VALUE);

        formMsg.setWrapText(true);
        return panel("Add Transaction", form, buttons, formMsg);
    }

    private VBox buildBudgetPanel() {
        monthBox.setMaxWidth(Double.MAX_VALUE);
        monthBox.setConverter(new StringConverter<>() {
            @Override public String toString(YearMonth ym) { return ym == null ? "" : Fmt.month(ym); }
            @Override public YearMonth fromString(String s) { return null; }
        });
        monthBox.valueProperty().addListener((o, a, b) -> {
            if (!updatingMonths && b != null) {
                budgetMsg.setText("");
                refresh();
            }
        });

        budgetField.setPromptText("Budget limit for this month");
        budgetField.setMaxWidth(Double.MAX_VALUE);
        Button set = new Button("Set Budget");
        set.getStyleClass().add("btn-primary");
        set.setOnAction(e -> setBudget());
        HBox setRow = new HBox(10, budgetField, set);
        HBox.setHgrow(budgetField, Priority.ALWAYS);

        budgetBar.setMaxWidth(Double.MAX_VALUE);
        budgetBar.setPrefHeight(18);
        budgetSummary.setWrapText(true);
        budgetSummary.getStyleClass().add("budget-summary");
        budgetMsg.setWrapText(true);

        Button view = new Button("View Budget Chart");
        view.getStyleClass().add("btn-secondary");
        view.setMaxWidth(Double.MAX_VALUE);
        view.setOnAction(e -> ChartWindow.budget(stage, store, selectedMonth()));

        return panel("Monthly Budget", formLabel("Month:"), monthBox, setRow, budgetBar, budgetSummary, budgetMsg, view);
    }

    private VBox buildHistory() {
        TableColumn<Transaction, String> date = new TableColumn<>("Date");
        date.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDate().format(Fmt.DATE)));
        date.setPrefWidth(110);

        TableColumn<Transaction, String> type = new TableColumn<>("Type");
        type.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getType()));
        type.setPrefWidth(90);
        type.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item);
                setStyle(empty ? "" : "-fx-font-weight: bold; -fx-text-fill: "
                        + ("Income".equals(item) ? GREEN : RED) + ";");
            }
        });

        TableColumn<Transaction, String> cat = new TableColumn<>("Category");
        cat.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCategory()));
        cat.setPrefWidth(150);

        TableColumn<Transaction, String> desc = new TableColumn<>("Description");
        desc.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDescription()));
        desc.setPrefWidth(300);

        TableColumn<Transaction, String> amt = new TableColumn<>("Amount");
        amt.setCellValueFactory(c -> new SimpleStringProperty(
                (c.getValue() instanceof Income ? "+" : "-") + Fmt.money(c.getValue().getAmount())));
        amt.setPrefWidth(150);
        amt.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item);
                setAlignment(Pos.CENTER_RIGHT);
                setStyle(empty ? "" : "-fx-font-weight: bold; -fx-text-fill: "
                        + (item != null && item.startsWith("+") ? GREEN : RED) + ";");
            }
        });

        table.getColumns().addAll(date, type, cat, desc, amt);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("No transactions yet. Add your first income or expense above."));
        table.setPrefHeight(300);

        Button chartBtn = new Button("View History Chart");
        chartBtn.getStyleClass().add("btn-primary");
        chartBtn.setOnAction(e -> ChartWindow.history(stage, store));

        Button delete = new Button("Delete Selected");
        delete.getStyleClass().add("btn-danger");
        delete.setOnAction(e -> deleteSelected());
        delete.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bar = new HBox(10, spacer, delete, chartBtn);
        bar.setAlignment(Pos.CENTER_RIGHT);

        return panel("Transaction History", bar, table);
    }

    // =====================================================================
    //  Actions
    // =====================================================================

    private YearMonth selectedMonth() {
        YearMonth ym = monthBox.getValue();
        return ym == null ? YearMonth.now() : ym;
    }

    private void addTransaction(boolean income) {
        BigDecimal amount = parseMoney(amountField.getText());
        if (amount == null) {
            showMsg(formMsg, "Enter a positive amount with at most two decimals (for example 25.50).", true);
            return;
        }
        LocalDate date;
        if (todayBox.isSelected()) {
            date = LocalDate.now();
        } else {
            try {
                date = LocalDate.parse(dateField.getText().trim(), DATE_INPUT);
            } catch (DateTimeParseException ex) {
                showMsg(formMsg, "Enter a real date in MM/DD/YYYY format.", true);
                return;
            }
        }
        String category = normalizeCategory(categoryBox.getEditor().getText());
        String description = descField.getText().trim();

        Transaction t = income ? new Income(date, amount, category, description)
                               : new Expense(date, amount, category, description);
        store.add(t);

        amountField.clear();
        descField.clear();
        categoryBox.getSelectionModel().clearSelection();
        categoryBox.getEditor().clear();
        showMsg(formMsg, (income ? "Income" : "Expense") + " of " + Fmt.money(amount) + " added.", false);
        ensureMonths();
        refresh();
    }

    private void setBudget() {
        BigDecimal limit = parseMoney(budgetField.getText());
        if (limit == null) {
            showMsg(budgetMsg, "Enter a positive budget with at most two decimals.", true);
            return;
        }
        store.setBudget(selectedMonth(), limit);
        budgetField.clear();
        showMsg(budgetMsg, "Budget for " + Fmt.month(selectedMonth()) + " set to " + Fmt.money(limit) + ".", false);
        refresh();
    }

    private void deleteSelected() {
        Transaction t = table.getSelectionModel().getSelectedItem();
        if (t == null) return;
        Alert a = new Alert(Alert.AlertType.CONFIRMATION,
                "Delete this " + t.getType().toLowerCase() + " of " + Fmt.money(t.getAmount()) + "?",
                ButtonType.OK, ButtonType.CANCEL);
        a.setHeaderText(null);
        a.initOwner(stage);
        a.showAndWait().ifPresent(b -> {
            if (b == ButtonType.OK) {
                store.remove(t);
                refresh();
            }
        });
    }

    // =====================================================================
    //  Helpers
    // =====================================================================

    private static BigDecimal parseMoney(String text) {
        if (text == null) return null;
        String s = text.trim().replace(",", "").replace("$", "");
        if (!s.matches("\\d{1,9}(\\.\\d{1,2})?")) return null;
        BigDecimal b = new BigDecimal(s).setScale(2);
        return b.signum() > 0 ? b : null;
    }

    private static String normalizeCategory(String raw) {
        String s = raw == null ? "" : raw.trim().replaceAll("\\s+", " ");
        if (s.isEmpty()) return "General";
        return s.substring(0, 1).toUpperCase() + s.substring(1).toLowerCase();
    }

    private static void showMsg(Label label, String text, boolean error) {
        label.setText(text);
        label.getStyleClass().removeAll("msg-ok", "msg-err");
        label.getStyleClass().add(error ? "msg-err" : "msg-ok");
    }

    /** Keeps the month list covering the earliest transaction through a year ahead. */
    private void ensureMonths() {
        YearMonth now = YearMonth.now();
        YearMonth start = now.minusMonths(11);
        YearMonth earliest = store.earliestMonth();
        if (earliest != null && earliest.isBefore(start)) start = earliest;
        List<YearMonth> months = new ArrayList<>();
        for (YearMonth ym = start; !ym.isAfter(now.plusMonths(12)); ym = ym.plusMonths(1)) months.add(ym);
        if (months.equals(monthBox.getItems())) return;

        YearMonth keep = monthBox.getValue();
        updatingMonths = true;
        monthBox.setItems(FXCollections.observableArrayList(months));
        monthBox.setValue(keep == null ? now : keep);
        updatingMonths = false;
    }

    private void refresh() {
        YearMonth ym = selectedMonth();
        BigDecimal balance = store.balance();
        BigDecimal limit = store.getBudget(ym);
        BigDecimal spent = store.monthSpent(ym);

        incomeVal.setText(Fmt.money(store.total(true)));
        expenseVal.setText(Fmt.money(store.total(false)));
        balanceVal.setText(Fmt.money(balance));
        balanceVal.setStyle("-fx-text-fill: " + (balance.signum() >= 0 ? BLUE : RED) + ";");
        budgetVal.setText(Fmt.money(limit));

        if (limit.signum() > 0) {
            double used = spent.doubleValue() / limit.doubleValue();
            budgetBar.setProgress(Math.min(1.0, used));
            String color = used >= 1.0 ? RED : used >= 0.75 ? "#f59e0b" : GREEN;
            budgetBar.setStyle("-fx-accent: " + color + ";");
            BigDecimal remaining = limit.subtract(spent);
            budgetSummary.setText(remaining.signum() >= 0
                    ? "Spent " + Fmt.money(spent) + " of " + Fmt.money(limit) + " - " + Fmt.money(remaining) + " remaining"
                    : "Spent " + Fmt.money(spent) + " of " + Fmt.money(limit) + " - over budget by " + Fmt.money(remaining.negate()));
        } else {
            budgetBar.setProgress(0);
            budgetSummary.setText("No budget set for " + Fmt.month(ym) + ". Spent so far: " + Fmt.money(spent));
        }

        table.setItems(FXCollections.observableArrayList(store.all()));
    }

    public static void main(String[] args) {
        launch(args);
    }
}
