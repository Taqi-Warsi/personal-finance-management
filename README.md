# Online Personal Finance Management Platform

A role-based personal finance system built with core Java, JDBC and MySQL. Users track
expenses and budgets, Financial Advisors give advice, and Admins manage the platform.

**Status: Review 1 (pre-midterm) complete.** The core Java layers are built and demoable.
Servlets, login/sessions and the dashboards are planned for Review 2.

## Tech stack
- Java 17, Maven
- MySQL 8 + JDBC (`mysql-connector-j`), raw `PreparedStatement` (no ORM)
- JUnit 5 (`ExpenseServiceIntegrationTest`: 24 MySQL integration & concurrency tests)

## Setup
1. Install JDK 17, MySQL Server and an IDE (IntelliJ IDEA used here).
2. Run `schema.sql` in MySQL Workbench. It creates the `pfm_db` database and six InnoDB tables.
   `spent_amount` is a stored running total, kept synchronized inside the same transaction as every expense change.
3. In `src/main/resources`, create `db.properties` (see `db.properties.example`):
   ```properties
   db.url=jdbc:mysql://localhost:3306/pfm_db
   db.username=root
   db.password=YOUR_PASSWORD
   ```
   Both `src/main/resources/db.properties` and `src/test/resources/db.properties` are gitignored so local credentials are never tracked.
4. Open the project in the IDE, let Maven download dependencies, then run `com.pfm.Main`.

`Main` is a demo runner. It creates its own temporary data and deletes it at the end, so it
is safe to run repeatedly.

### Running Integration & Concurrency Tests (`pfm_test_db`)
1. Create a separate `pfm_test_db` schema using the table definitions in `schema.sql` (never run destructive or concurrency tests against `pfm_db`).
2. Create `src/test/resources/db.properties` (gitignored) pointing `db.url` to `jdbc:mysql://localhost:3306/pfm_test_db` with your local MySQL credentials.
3. Run:
   ```bash
   mvn clean compile
   mvn test
   ```
   `ExpenseServiceIntegrationTest` verifies that the active catalog is `pfm_test_db`, runs 24 integration and multi-threaded concurrency tests (expense creation, editing, deletion, ownership checks, rollback, negative-total protection, overspending, budget initialization backfill, deterministic lock ordering, and SQL reconciliation), and cleans up its isolated test users afterward.

## Project structure
```
com.pfm.model       Domain classes: AppUser (abstract) -> Admin, FinancialAdvisor, User;
                    Expense, Budget, Advice, Feedback, Interaction; Role enum;
                    Reportable and Notifiable interfaces
com.pfm.exception   InvalidBudgetException, InsufficientDataException,
                    UnauthorizedAccessException, DataAccessException
com.pfm.dao         Dao<T> interface + UserDao, ExpenseDao, BudgetDao,
                    AdviceDao, FeedbackDao, InteractionDao
com.pfm.service     ExpenseService (transactional add/update/delete),
                    BudgetService (transactional budget creation with historical sum),
                    ReportService (collections/streams), AccessControl (role permission checks)
com.pfm.thread      BudgetMonitor (background thread), SyncDemo (synchronization demo)
com.pfm.util        DBConnectionUtil (reads db.properties)
```
Layering rule: services call DAOs, DAOs call JDBC. No SQL exists outside the DAO classes (except test fixtures/verification in `src/test`).

## Java Concepts Demonstrated

### 1. Object-Oriented Programming
- **Abstraction:** The abstract `AppUser` class defines a common base for application users.
- **Inheritance:** `Admin`, `FinancialAdvisor`, and `User` extend `AppUser`.
- **Polymorphism:** Subclasses provide their own implementations of role-specific methods (`getDashboardSummary()`, `getPermissions()`).
- **Encapsulation:** Domain classes use controlled access to their data through fields and validation methods.
- **Interfaces:** `Reportable` and `Notifiable` define shared behavioral contracts.

### 2. Collections and Generics
- Generic `Dao<T>` interface.
- `List`, `Map`, and `Set` (`TreeSet`) for grouping expenses, calculating totals, and tracking categories.
- Sorting budgets using comparators and stream collectors for report generation.

### 3. Exception Handling
- Custom checked (`InvalidBudgetException`, `InsufficientDataException`) and unchecked (`UnauthorizedAccessException`, `DataAccessException`) exceptions for validation, authorization, and database failures.

### 4. JDBC and Transaction Management
- `DriverManager` via `DBConnectionUtil`, parameterized `PreparedStatement` queries, and try-with-resources for JDBC statements/results.
- Explicit service-owned transactions (`setAutoCommit(false)`, `commit()`, `rollback()`) across `ExpenseService` (`addExpense`, `updateExpense`, `deleteExpense`) and `BudgetService.createBudget()`.

## Review 1 rubric: where each item lives

| Rubric item | Marks | Where to look |
|---|---|---|
| **OOP** (inheritance, polymorphism, exceptions, interfaces) | 10 | **Inheritance:** `Admin`, `FinancialAdvisor`, `User` extend abstract `AppUser`. **Polymorphism:** each subclass overrides `getDashboardSummary()` and `getPermissions()`; `AccessControl.require()` relies on it. **Interfaces:** `Reportable`, `Notifiable`. **Exceptions:** four custom exceptions in `com.pfm.exception`; checked (`InvalidBudgetException`, `InsufficientDataException`) vs unchecked (`UnauthorizedAccessException`, `DataAccessException`). |
| **Collections & Generics** | 6 | Generic `Dao<T>` interface. `ReportService`: `Map<String, List<Expense>>`, `Map<String, BigDecimal>`, `Set<String>` (sorted `TreeSet`), `List<Budget>` sorted with a `Comparator`, streams and collectors. |
| **Multithreading & Synchronization** | 4 | `BudgetMonitor` runs on a `ScheduledExecutorService` and flags budgets at 80% or more. `SyncDemo` runs two threads on shared state, with and without `synchronized`. `ExpenseService` serializes concurrent expense mutations with database row locking (`SELECT ... FOR UPDATE`) and deterministic budget lock ordering. |
| **Classes for DB operations** | 7 | Model classes mirror the six tables. Six DAO classes implement full CRUD plus finder methods such as `findByUserId` and `findByStatus`. |
| **JDBC** | 3 | `DBConnectionUtil` (credentials read from a properties file, not hardcoded). Every query uses `PreparedStatement` with bound parameters, and try-with-resources closes every `Connection`, `Statement` and `ResultSet`. |
| **JDBC / transaction management** | 3 | `ExpenseService` (`addExpense`, `updateExpense`, `deleteExpense`) and `BudgetService.createBudget()`: single `Connection`, `setAutoCommit(false)`, `commit()`, and `rollback()` with suppressed-exception preservation. DAOs expose `Connection`-accepting overloads and never commit, roll back, or close caller-owned connections. |

## Design decisions
- **`BigDecimal` for money**, never `double` or `float`, because binary floating point cannot represent
  amounts like 0.10 exactly. Database totals use SQL-side `BigDecimal` deltas in `BudgetDao.adjustSpent()`.
- **Expense lifecycle & budget synchronization:**
  - `ExpenseService.addExpense()` inserts a valid expense and increments any matching budget's `spent_amount` in one transaction.
  - `ExpenseService.updateExpense(userId, expenseId, updatedExpense)` locks the owned expense row first (`SELECT ... FOR UPDATE`), locks affected budget rows in deterministic `(userId, category, month)` order, updates the expense, and applies the net difference (same budget) or subtracts from the old budget and adds to the new budget (category/month change), skipping zero-delta adjustments.
  - `ExpenseService.deleteExpense(userId, expenseId)` locks the owned expense row, locks any matching budget row, deletes the expense, and subtracts its amount from `spent_amount`.
  - Negative budget totals are prevented (`WHERE id = ? AND spent_amount + ? >= 0`); insufficient stored spending throws `DataAccessException` and rolls back the full transaction rather than clamping to zero.
- **User ownership enforcement:** `ExpenseDao` scopes locking reads, updates, and deletes by both explicit `expenseId` and `userId` arguments (`WHERE id = ? AND user_id = ?`). Nonexistent expenses and expenses belonging to another user both throw `UnauthorizedAccessException` without leaking existence. Non-zero mismatching DTO IDs (`id` / `userId`) are rejected, and `user_id` is never updated.
- **Missing-budget policy & historical backfill:** Expenses may exist without a matching budget; `addExpense`, `updateExpense`, and `deleteExpense` do not auto-create missing budgets. When `BudgetService.createBudget()` creates a budget later, it inserts the budget row first (acquiring the `uq_budget` row lock) and initializes `spent_amount` from `COALESCE(SUM(expenses.amount), 0)` for matching `(user_id, category, month)` rows in the same transaction.
- **Overspending is recorded and flagged.** An expense above the budget limit is recorded and
  the budget is flagged as over limit (`isExceeded()`); `InvalidBudgetException` is thrown for
  invalid budget or expense input (such as a duplicate budget or a non-positive amount).
- **Passwords are stored as hashes.** `AppUser.toString()` deliberately omits the hash so it
  cannot leak into logs. (Real hashing is wired in with login, in Review 2.)
- **Synchronization, honestly stated:** `ExpenseService` serializes concurrent expense updates and deletes
  with database row locking (`SELECT ... FOR UPDATE`) and deterministic lock ordering under MySQL InnoDB `REPEATABLE-READ`, and `SyncDemo` uses `synchronized`
  blocks to show what goes wrong with unprotected shared in-memory state.
- **Exceptions are wrapped & cleanup separated:** DAOs convert `SQLException` into an unchecked
  `DataAccessException`, so failures surface instead of being swallowed. Service methods attach rollback failures via `addSuppressed()`, skip unsafe `setAutoCommit(true)` restoration after failed rollbacks or uncertain commits, and do not report post-commit cleanup warnings as transaction failures.

## Demo script (`Main`)
| Section | Shows |
|---|---|
| 1. Transaction success | Three expenses commit; the budget total updates to 750.00 |
| 2. Transaction rollback | A forced failure after the insert leaves row count and budget unchanged |
| 3. Overspend recorded and flagged | An expense above the limit is recorded and the budget is flagged; duplicate and invalid budgets are rejected |
| 4. Collections and generics | Grouping, totals, top category, budgets sorted by usage |
| 5. Background monitor thread | `pool-1-thread-1` prints alerts for budgets at 80% or more |
| 6. Synchronization demo | Unsynchronized total is wrong; synchronized total is exactly 100000 |
| 7. Advice, feedback, interactions | Create, update and read through the three remaining DAOs |
| 8. Custom exceptions | `InsufficientDataException` and `UnauthorizedAccessException` triggered |

## Roadmap (Review 2)
- Servlets with `init`, `doGet`, `doPost`, `destroy`, and session handling
- Login with salted password hashing, and a filter for role-based access
- JSP dashboards for Admin, Financial Advisor and User
- Extra features: CSV export of reports, rule-based advice suggestions
