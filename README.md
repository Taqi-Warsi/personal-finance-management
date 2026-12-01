# Online Personal Finance Management Platform

A role-based personal finance system built with core Java, JDBC and MySQL. Users track
expenses and budgets, Financial Advisors give advice, and Admins manage the platform.

**Status: Review 1 (pre-midterm) complete.** The core Java layers are built and demoable.
Servlets, login/sessions and the dashboards are planned for Review 2.

## Tech stack
- Java 17, Maven
- MySQL 8 + JDBC (`mysql-connector-j`), raw `PreparedStatement` (no ORM)
- JUnit 5 (declared, tests to come)

## Setup
1. Install JDK 17, MySQL Server and an IDE (IntelliJ IDEA used here).
2. Run `schema.sql` in MySQL Workbench. It creates the `pfm_db` database and six tables.
   `spent_amount` is a stored running total, updated in the same transaction as every expense change.
3. In `src/main/resources`, create `db.properties` (see `db.properties.example`):
   ```properties
   db.url=jdbc:mysql://localhost:3306/pfm_db
   db.username=root
   db.password=YOUR_PASSWORD
   ```
4. Open the project in the IDE, let Maven download dependencies, then run `Main`.

`Main` is a demo runner. It creates its own temporary data and deletes it at the end, so it
is safe to run repeatedly.

## Project structure
```

This asks Maven to clean previous build output, compile the project, and package it.

To compile without packaging, use:

```bash
mvn clean compile
```

A successful build verifies compilation and dependency resolution. It does not, by itself, prove that the database connection or every feature works.

**Note:** The project declares JUnit 5 as a test dependency. Automated test coverage should be described according to the tests actually present in the repository. Do not treat a successful build as evidence that a complete automated test suite exists.

---

## Demo Guide

Running `Main` demonstrates the implemented backend functionality.

| Demo | What it demonstrates |
|---|---|
| Transaction success | Multiple expense operations commit and the budget total is updated |
| Transaction rollback | A forced failure causes related database changes to be rolled back |
| Budget validation | An expense exceeding the configured limit is rejected |
| Collections and generics | Expense grouping, totals, category analysis, and budget sorting |
| Background monitoring | A background task reports budgets at or above 80% utilization |
| Synchronization | Compares shared-state updates with and without synchronization |
| Advice, feedback, and interactions | Demonstrates operations using the corresponding DAO classes |
| Custom exceptions | Demonstrates selected application-specific exception paths |

### Expected Demonstration Results

The current demo is designed to illustrate results such as:

- A successful transaction updating the budget total to `750.00`.
- A failed transaction leaving the relevant expense count and budget total unchanged.
- Rejection of an expense that exceeds its configured budget limit.
- Budget-monitor alerts for utilization of 80% or more.
- A synchronized counter reaching `100000` in the synchronization demonstration.

Exact output depends on the current implementation and configuration. Use the output from your own successful run when preparing screenshots for your project review.

### Temporary Data

The `Main` demo runner creates temporary data and removes it at the end of its execution. The demo is designed to be repeatable without accumulating its demonstration records.

---

## Java Concepts Demonstrated

### 1. Object-Oriented Programming

**Abstraction**

The abstract `AppUser` class defines a common base for application users.

**Inheritance**

`Admin`, `FinancialAdvisor`, and `User` extend `AppUser`.

**Polymorphism**

Subclasses provide their own implementations of role-specific methods, such as dashboard summaries and permissions.

**Encapsulation**

Domain classes use controlled access to their data through fields and methods.

**Interfaces**

The project includes interfaces such as `Reportable` and `Notifiable`.

### 2. Collections and Generics

- Generic `Dao<T>` interface.
- Lists for storing and processing records.
- Maps for grouping expenses and calculating totals.
- Sets for tracking distinct categories.
- Sorting using comparators.
- Streams and collectors for report generation.

### 3. Exception Handling

The application defines custom exceptions to represent invalid budgets, insufficient data, unauthorized access, and data-access failures.

### 4. JDBC and Database Operations

- `DriverManager` for JDBC connections.
- `PreparedStatement` for parameterized SQL operations.
- Try-with-resources for managing JDBC resources.
- DAO classes for CRUD and finder operations.
- Explicit transaction handling for related database changes.

### 5. Transaction Management

The expense service uses transaction operations such as:

```java
connection.setAutoCommit(false);
connection.commit();
connection.rollback();
```
Layering rule: services call DAOs, DAOs call JDBC. No SQL exists outside the DAO classes.

## Review 1 rubric: where each item lives

| Rubric item | Marks | Where to look |
|---|---|---|
| **OOP** (inheritance, polymorphism, exceptions, interfaces) | 10 | **Inheritance:** `Admin`, `FinancialAdvisor`, `User` extend abstract `AppUser`. **Polymorphism:** each subclass overrides `getDashboardSummary()` and `getPermissions()`; `AccessControl.require()` relies on it. **Interfaces:** `Reportable`, `Notifiable`. **Exceptions:** four custom exceptions in `com.pfm.exception`; checked (`InvalidBudgetException`, `InsufficientDataException`) vs unchecked (`UnauthorizedAccessException`, `DataAccessException`). |
| **Collections & Generics** | 6 | Generic `Dao<T>` interface. `ReportService`: `Map<String, List<Expense>>`, `Map<String, BigDecimal>`, `Set<String>` (sorted `TreeSet`), `List<Budget>` sorted with a `Comparator`, streams and collectors. |
| **Multithreading & Synchronization** | 4 | `BudgetMonitor` runs on a `ScheduledExecutorService` and flags budgets at 80% or more. `SyncDemo` runs two threads on shared state, with and without `synchronized`. `ExpenseService` serializes concurrent expense updates with database row locking (`SELECT ... FOR UPDATE`). |
| **Classes for DB operations** | 7 | Model classes mirror the six tables. Six DAO classes implement full CRUD plus finder methods such as `findByUserId` and `findByStatus`. |
| **JDBC** | 3 | `DBConnectionUtil` (credentials read from a properties file, not hardcoded). Every query uses `PreparedStatement` with bound parameters, and try-with-resources closes every `Connection`, `Statement` and `ResultSet`. |
| **JDBC / transaction management** | 3 | `ExpenseService.addExpense()`: `setAutoCommit(false)`, then `commit()` or `rollback()`. Inserting an expense and updating its budget succeed or fail together. DAOs expose `Connection`-accepting overloads so both writes share one connection. |

## Design decisions
- **`BigDecimal` for money**, never `double`, because binary floating point cannot represent
  amounts like 0.10 exactly.
- **Overspending is recorded and flagged.** An expense above the budget limit is recorded and
  the budget is flagged as over limit (`isExceeded()`); `InvalidBudgetException` is thrown for
  invalid budget or expense input (such as a duplicate budget or a non-positive amount).
- **Passwords are stored as hashes.** `AppUser.toString()` deliberately omits the hash so it
  cannot leak into logs. (Real hashing is wired in with login, in Review 2.)
- **Synchronization, honestly stated:** `ExpenseService` serializes concurrent expense updates
  with database row locking (`SELECT ... FOR UPDATE`), and `SyncDemo` uses `synchronized`
  blocks to show what goes wrong with unprotected shared in-memory state.
- **Exceptions are wrapped:** DAOs convert `SQLException` into an unchecked
  `DataAccessException`, so failures surface instead of being swallowed.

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
