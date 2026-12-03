# SpendWise — JavaFX Personal Finance Tracker

UML Diagram is in the report ;)

## Requirements
- JDK 21 or newer
- Apache NetBeans with Maven support
- Internet the first time Maven downloads JavaFX

## Run in NetBeans
1. Unzip, then File → Open Project → choose the `SpendWiseFX-master` folder (the one with `pom.xml`).
2. Right-click the project → Clean and Build.
3. Right-click the project → Run (or Custom → Goals → `clean javafx:run`).
4. Main class: `com.mycompany.spendwisefx.App`.

## Features
- Four dashboard cards — **click any of them for charts**:
  - Total Income: pie by category + bar by month
  - Total Expenses: pie by category + bar by month
  - Remaining Balance: income vs expenses by month + balance trend line
  - Monthly Budget: progress bar, spent-vs-remaining pie, daily spending line against the budget limit, category breakdown
- **View History Chart** button on the transaction history: monthly overview, balance trend, category pies
- Add income/expense with amount, date (today or MM/DD/YYYY), description and category
- Month selector with an independent budget per calendar month
- Delete a selected transaction
- Data saved automatically to `~/.spendwise/spendwise-fx-data.txt`
