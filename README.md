# Online Personal Finance Management Platform

## Overview & Problem Statement
Managing personal expenses, monthly category budgets, and long-term savings goals across disconnected spreadsheets or manual notes often leads to overspending, stale budget totals, and missed financial targets. The **Online Personal Finance Management Platform** solves this with a role-based web application where users track expenses with transaction-safe budget synchronization, monitor savings goals, and collaborate with financial advisors, while administrators manage platform accounts and user feedback.

## Implemented Features & User Roles

### `USER`
- **Public Registration & Login:** Self-registration (`USER` role only) and session-based authentication.
- **Expense Management (`/user/expenses`):** Create, edit, delete, and date-range filter expenses in INR (`₹`). Every expense mutation atomically updates matching monthly budget `spent_amount` totals in the same MySQL transaction.
- **Budget Management (`/user/budgets`):** Create monthly category budgets (with historical expense backfill), update limits, delete budgets, filter by month (`YYYY-MM`), and track utilization (`Within Limit`, `Near Limit`, `Exceeded`).
- **Financial Goals (`/user/goals`):** Create goals, edit targets/deadlines, record incremental savings contributions with row-level locking, and automatically transition completed goals.
- **Financial Reports (`/user/reports`):** View monthly or custom date-range reports with total expenses, top spending category, category breakdown, budget summary, and cumulative goal summary.
- **Advisor Advice (`/user/advice`):** Read-only view of advisor-provided financial recommendations scoped strictly to the authenticated user.
- **Feedback & Support (`/user/feedback`):** CSRF-protected feedback submission (Post/Redirect/Get) and submission history (`OPEN`, `IN_PROGRESS`, `RESOLVED`) scoped to the authenticated user.

### `ADVISOR`
- **Advisor Console (`/advisor/advice`):** Create, edit, and delete personalized financial advice for users, send interaction messages, and view per-user or advisor-wide conversation history.

### `ADMIN`
- **Admin Dashboard (`/admin/dashboard`):** List and filter user feedback (`OPEN`, `IN_PROGRESS`, `RESOLVED`), update feedback status, and provision `USER` or `ADVISOR` accounts.

## Technology Stack
- **Language:** Java 17
- **Web Layer:** Jakarta Servlet 6.0, Jakarta Server Pages (JSP), Apache Tomcat 10.1
- **Data Access:** JDBC (`mysql-connector-j` 8.4.0) with parameterized `PreparedStatement` queries (no ORM)
- **Database:** MySQL 8.0.16+ (InnoDB)
- **Build & Packaging:** Apache Maven (`war` packaging)
- **Testing:** JUnit 5 (`junit-jupiter` 5.10.2)

## Layered Architecture
```text
HTTP Request
   │
   ▼
AuthenticationFilter (/*)  ──▶ SessionActorResolver & AccessControl (Role enforcement)
   │
   ▼
Jakarta Servlets           ──▶ Thin controllers (validation, CSRF check, PRG redirects)
   │
   ▼
Service Layer              ──▶ Business rules, transactions (commit/rollback), row locking
   │
   ▼
DAO Layer                  ──▶ Parameterized PreparedStatements & ResultSet mapping
   │
   ▼
MySQL 8 (pfm_db)
```
JSP views under `WEB-INF/views/` render HTML using shared FinTech design-system fragments (`styles.jspf`, `sidebar.jspf`, `scripts.jspf`) documented in `design-system/MASTER.md`.

## Database Schema (7 Tables)
Defined in `schema.sql` (`pfm_db`):
1. **`users`**: Stores user accounts (`id`, `name`, `email` unique, `password_hash`, `role` `ENUM('ADMIN','ADVISOR','USER')`, `created_at`).
2. **`expenses`**: Stores user expenses (`id`, `user_id`, `category`, `amount > 0`, `expense_date`, `note`).
3. **`budgets`**: Stores monthly category limits and transaction-synchronized `spent_amount` (`uq_budget` on `(user_id, category, month)`).
4. **`advice`**: Stores advisor-to-user financial advice records.
5. **`feedback`**: Stores user feedback and triage status (`OPEN`, `IN_PROGRESS`, `RESOLVED`).
6. **`interactions`**: Stores advisor-user interaction messages and timestamps.
7. **`goals`**: Stores savings goals (`target_amount`, `saved_amount`, `deadline`, `status` `ENUM('ACTIVE','COMPLETED')`).

## Security Controls
- **Password Hashing (`PasswordUtil`):** `PBKDF2WithHmacSHA256` with 16-byte `SecureRandom` salt, `600,000` iterations, 256-bit key, constant-time `MessageDigest.isEqual` verification, and password array zeroing.
- **Role-Based Authorization (`AuthenticationFilter` + `AccessControl`):** Centralizes route protection (`/user/*`, `/advisor/*`, `/admin/*`), redirects unauthenticated requests to `/login`, and returns `403` for unauthorized roles.
- **CSRF Protection (`CsrfTokenManager`):** Per-session tokens validated on state-changing `POST` requests.
- **XSS Prevention (`HtmlEscaper`):** Escapes dynamic output across JSP views.
- **Session Hardening (`web.xml` + `AuthenticationServlet`):** `HttpOnly` cookie tracking, session ID rotation on login (`req.changeSessionId()`), and session invalidation on logout.
- **SQL Injection Prevention:** All queries use `PreparedStatement` with bound parameters.

## Project Structure
```text
design-system/
  MASTER.md                    FinTech + Swiss Minimalism design system
src/main/java/com/pfm/
  Main.java                    CLI demonstration runner
  dao/                         Generic Dao<T> + 7 JDBC DAO implementations
  exception/                   Custom checked & unchecked domain exceptions
  model/                       AppUser hierarchy, domain entities, Reportable/Notifiable
  service/                     Transactional services & AccessControl
  thread/                      BudgetMonitor & SyncDemo
  util/                        DBConnectionUtil, PasswordUtil
  web/filter/                  AuthenticationFilter
  web/security/                CsrfTokenManager, SessionActorResolver
  web/servlet/                 Health, Authentication, Expense, Budget, Goal, Report, UserAdvice, UserFeedback, Advisor, Admin
  web/util/                    HtmlEscaper
src/main/webapp/
  WEB-INF/web.xml              Jakarta Servlet 6.0 descriptor
  WEB-INF/views/               JSP views & shared includes (styles, sidebar, scripts)
src/test/java/com/pfm/         Unit, MySQL integration, filter, and servlet tests
schema.sql                     Full MySQL schema (7 tables)
migration_01_constraints.sql   Constraint migration script
migration_02_goals.sql         Goals table migration script
```

## Prerequisites
- **JDK:** 17+
- **Maven:** 3.9+ (or IntelliJ IDEA bundled Maven)
- **MySQL Server:** 8.0.16+
- **Servlet Container:** Apache Tomcat 10.1+

## Database Setup & Configuration
1. Execute `schema.sql` in MySQL Workbench or CLI (`mysql -u root -p < schema.sql`) to create `pfm_db` and all seven tables. For older databases missing `goals`, run `migration_02_goals.sql` after `USE pfm_db;`.
2. Create `src/main/resources/db.properties` (gitignored; see `src/main/resources/db.properties.example`):
   ```properties
   db.url=jdbc:mysql://localhost:3306/pfm_db
   db.username=root
   db.password=YOUR_MYSQL_PASSWORD
   ```
3. *(Optional for integration tests)* Create `pfm_test_db` with the table definitions from `schema.sql` and configure `src/test/resources/db.properties` pointing to `jdbc:mysql://localhost:3306/pfm_test_db`.

## Build & Deployment
1. Build and run the full test suite:
   ```bash
   mvn -B clean package
   ```
   This generates `target/personal-finance-platform.war`.
2. Deploy to Apache Tomcat 10.1:
   - Copy `target/personal-finance-platform.war` to `<TOMCAT_HOME>/webapps/personal-finance-platform.war`.
   - Start Tomcat (`<TOMCAT_HOME>/bin/startup.bat` on Windows or `startup.sh` on Linux/macOS).
   - Open `http://localhost:8080/personal-finance-platform/` (health endpoint: `/health`).

## Verified Test Results
- **Maven Regression Suite (`mvn -B clean package`):** `Tests run: 200, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`), covering `138` unit tests (`AuthenticationFilterTest` and all 9 servlet test suites) and `62` MySQL integration/concurrency tests.
- **Live Tomcat 10.1 Verification:** Verified `USER` registration/login, dashboard navigation, `/user/advice` viewing, and `/user/feedback` submission and history.

## Future Enhancements
- CSV/PDF export for monthly financial reports.
- Custom styled `403`/`404` error pages in `web.xml`.
- Scheduled email/in-app alerts for budgets exceeding 80% utilization.
