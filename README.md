# Online Personal Finance Management Platform

A role-based personal finance system built with core Java, JDBC and MySQL. Users track
expenses and budgets, Financial Advisors give advice, and Admins manage the platform.

**Status: Review 2 complete.** Transaction-safe expense/budget operations, PBKDF2 backend authentication, financial goals & savings tracking, Jakarta Servlet 6.0 / JSP web controllers, CSRF protection, and centralized role-based authorization (`AuthenticationFilter`) are implemented and tested.

## Tech stack
- Java 17, Maven
- Jakarta Servlet 6.0, JSP, Apache Tomcat 10.1
- MySQL 8 + JDBC (`mysql-connector-j`), raw `PreparedStatement` (no ORM)
- JUnit 5 (188 unit, MySQL integration, filter, and servlet tests)

## Setup
1. Install JDK 17+, Maven 3.9+, MySQL Server 8.0.16+, and Apache Tomcat 10.1.
2. Run `schema.sql` in MySQL Workbench (or `mysql -u root -p < schema.sql`). It creates the `pfm_db` database and seven InnoDB tables (`users`, `expenses`, `budgets`, `advice`, `feedback`, `interactions`, `goals`). For existing `pfm_db` databases without `goals`, run `migration_02_goals.sql` after selecting `USE pfm_db;` and verifying `SELECT DATABASE();`.
   `spent_amount` is a stored running total, kept synchronized inside the same transaction as every expense change.
3. In `src/main/resources`, create `db.properties` (see `db.properties.example`):
   ```properties
   db.url=jdbc:mysql://localhost:3306/pfm_db
   db.username=root
   db.password=YOUR_PASSWORD
   ```
   Both `src/main/resources/db.properties` and `src/test/resources/db.properties` are gitignored so local credentials are never tracked.
4. Build the WAR and run all tests:
   ```bash
   mvn -B clean package
   ```
   This produces `target/personal-finance-platform.war`.
5. Deploy and run on Apache Tomcat 10.1:
   - Copy `target/personal-finance-platform.war` to `<TOMCAT_HOME>/webapps/personal-finance-platform.war`.
   - Start Tomcat (`<TOMCAT_HOME>/bin/startup.bat` on Windows or `startup.sh` on Linux/macOS).
   - Open `http://localhost:8080/personal-finance-platform/` in a browser (health check: `/health`).

## Web Routes and User Roles
Public routes:
- `/` — Home page and role-aware navigation
- `/health` — Deployment health check (`200 OK`)
- `/login` — Credential login
- `/register` — Public `USER` registration
- `/logout` — Session-invalidating logout (`POST`)

Role-protected routes (enforced by `AuthenticationFilter`):
- `USER`: `/user/expenses`, `/user/budgets`, `/user/goals`, `/user/reports`
- `ADVISOR`: `/advisor/advice` (create/update/delete advice, send interactions, view conversations)
- `ADMIN`: `/admin/dashboard` (list/filter feedback, update feedback status, create `USER` and `ADVISOR` accounts)

For CLI backend demonstration, you can also run `com.pfm.Main`.

`Main` is a demo runner. It creates its own temporary data (using literal `"hash"` placeholder values for non-authentication DAO/transaction demonstrations) and deletes it at the end, so it is safe to run repeatedly.

### Running Integration & Concurrency Tests (`pfm_test_db`)
1. Create a separate `pfm_test_db` schema (never run destructive or concurrency tests against `pfm_db`). Note that `schema.sql` starts with `CREATE DATABASE IF NOT EXISTS pfm_db;` and `USE pfm_db;`, so executing `schema.sql` unchanged targets the development database (`pfm_db`). To prepare `pfm_test_db` safely without touching `pfm_db`:
   - Run `CREATE DATABASE IF NOT EXISTS pfm_test_db; USE pfm_test_db;` first,
   - Verify `SELECT DATABASE();` returns `pfm_test_db`,
   - Execute only the `CREATE TABLE IF NOT EXISTS ...` statements from `schema.sql` (omitting lines 5–6).
2. Create `src/test/resources/db.properties` (gitignored) pointing `db.url` to `jdbc:mysql://localhost:3306/pfm_test_db` with your local MySQL credentials.
3. Run:
   ```bash
   mvn clean compile
   mvn test
   ```
   `ExpenseServiceIntegrationTest` verifies that the active catalog is `pfm_test_db`, runs 24 integration and multi-threaded concurrency tests (expense creation, editing, deletion, ownership checks, rollback, negative-total protection, overspending, budget initialization backfill, deterministic lock ordering, and SQL reconciliation), and cleans up its isolated test users afterward.
   `AuthenticationServiceIntegrationTest` verifies `pfm_test_db` and runs 13 authentication tests, and `GoalServiceIntegrationTest` verifies `pfm_test_db` and runs 5 goal/savings integration & concurrency tests (creation, ownership isolation, updates including reopening completed goals, excess/completed rejections, rollback, and concurrent contributions), while `AccessControlTest` (5), `GoalServiceTest` (4), and `PasswordUtilTest` (10) run standalone unit tests.

## Project structure
```
com.pfm.model       Domain classes: AppUser (abstract) -> Admin, FinancialAdvisor, User;
                    Expense, Budget, Goal, Advice, Feedback, Interaction;
                    Role and GoalStatus enums; Reportable and Notifiable interfaces
com.pfm.exception   InvalidBudgetException, InsufficientDataException,
                    UnauthorizedAccessException, DataAccessException
com.pfm.dao         Dao<T> interface + UserDao, ExpenseDao, BudgetDao, GoalDao,
                    AdviceDao, FeedbackDao, InteractionDao
com.pfm.service     AuthenticationService (registration & PBKDF2 login),
                    ExpenseService (transactional add/update/delete),
                    BudgetService (transactional budget creation with historical sum),
                    GoalService (transactional goals & savings tracking),
                    ReportService (collections/streams), AccessControl (role permission checks)
com.pfm.thread      BudgetMonitor (background thread), SyncDemo (synchronization demo)
com.pfm.util        DBConnectionUtil (reads db.properties),
                    PasswordUtil (PBKDF2WithHmacSHA256 hashing & verification)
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
- **Authentication & salted PBKDF2 password hashing:**
  - **Password hashing (`PasswordUtil`):** Passwords are hashed using `PBKDF2WithHmacSHA256` with a 16-byte `SecureRandom` salt, `600,000` iterations, and a 256-bit derived key, stored in `users.password_hash` (`VARCHAR(255)`) as `pbkdf2_sha256:v1:600000:<base64Salt>:<base64Hash>`. `PBEKeySpec.clearPassword()` and `char[]` zeroing run in `finally` blocks, verification uses `MessageDigest.isEqual` for constant-time comparison, and malformed, unsupported, or out-of-bounds hashes (iterations outside `100,000`–`2,000,000`, invalid salt/digest lengths) return `false` safely.
  - **Authentication & role identification (`AuthenticationService` + `UserDao`):** Public `AuthenticationService.register()` assigns `Role.USER` only (rejecting `ADMIN` or `ADVISOR` requests with `UnauthorizedAccessException`), while `AuthenticationService.createAccount(actor, ...)` gates privileged account creation behind `AccessControl.require(actor, "MANAGE_USERS")`. `AuthenticationService.authenticate()` normalizes the unique `email` identifier, fetches the account through `UserDao.findByEmail()`, verifies the password hash (running a pre-encoded dummy verification when an account does not exist to reduce timing differences without runtime hashing overhead), and rejects invalid credentials with a generic `UnauthorizedAccessException("Invalid email or password")` without revealing account existence. `UserDao.mapRow()` hydrates the matching `Role` (`ADMIN`, `ADVISOR`, `USER`) into `Admin`, `FinancialAdvisor`, or `User`, which works directly with `AccessControl.require()`.
  - **No schema change required:** The existing `users` table in `schema.sql` (`email VARCHAR(150) NOT NULL UNIQUE`, `password_hash VARCHAR(255) NOT NULL`, `role ENUM('ADMIN', 'ADVISOR', 'USER') NOT NULL`) already supports the authentication flow.
  - `AppUser.toString()` deliberately omits `passwordHash` so hashes cannot leak into logs.
- **Financial goals & savings tracking (`GoalService` + `GoalDao`):**
  - **Permissions & ownership:** Only `User` holds `MANAGE_GOALS`; `Admin` and `FinancialAdvisor` are denied private goal access. All `GoalDao` queries scope operations by `user_id`, and missing or non-owned goals throw `UnauthorizedAccessException`.
  - **Exact monetary validation:** Monetary inputs (`targetAmount`, `savedAmount`, `contribution`) reject more than 2 decimal places (`RoundingMode.UNNECESSARY`) and values exceeding `DECIMAL(12,2)` (`9,999,999,999.99`) rather than silently rounding.
  - **Lifecycle & concurrency:** Goals start at `0.00` saved (`ACTIVE`). `GoalService.addSavings()` locks the owned goal row (`SELECT ... FOR UPDATE`), rejects contributions to `COMPLETED` goals or amounts exceeding remaining target, updates `saved_amount` atomically in a transaction, and transitions status to `COMPLETED` when `saved_amount == target_amount`. Increasing `targetAmount` above `savedAmount` in `GoalService.updateGoal()` reopens a `COMPLETED` goal back to `ACTIVE` (lowering `targetAmount` below `savedAmount` is rejected).
  - **Progress calculations:** `remainingAmount = targetAmount - savedAmount` (bounded at `0.00`), and `progressPercentage = (savedAmount * 100) / targetAmount` rounded to scale `2` with `RoundingMode.HALF_UP` (e.g., `20,000.00` of `80,000.00` -> `60,000.00` remaining, `25.00%`).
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
