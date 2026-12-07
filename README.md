# Personal Finance Management Platform

A Java Servlet-based web application for managing personal finances. The platform helps users track expenses, organize budgets, set savings goals, and review financial reports. It also includes separate Advisor and Admin areas with role-based access.

**Repository:** https://github.com/Taqi-Warsi/personal-finance-management

---

## Table of Contents

- [Project Overview](#project-overview)
- [Features](#features)
- [Technology Stack](#technology-stack)
- [Application Roles](#application-roles)
- [Application Architecture](#application-architecture)
- [Security](#security)
- [Prerequisites](#prerequisites)
- [Database Setup](#database-setup)
- [Build and Deployment](#build-and-deployment)
- [Application Routes](#application-routes)
- [Testing](#testing)
- [Project Structure](#project-structure)
- [Known Scope and Future Enhancements](#known-scope-and-future-enhancements)
- [Troubleshooting](#troubleshooting)
- [Author](#author)

---

## Project Overview

The **Personal Finance Management Platform** is developed using Java Servlets, JSP, JDBC, and MySQL. It follows a layered application structure that separates request handling, business logic, and database operations.

The application supports three roles:

- **User:** manages personal expenses, budgets, savings goals, reports, advisor advice, and feedback.
- **Advisor:** provides financial advice and manages advisor-related interactions.
- **Admin:** accesses administrative functions, including account provisioning and feedback management.

The interface uses a responsive FinTech-inspired design for desktop, tablet, and mobile screen sizes.

## Features

### User Features

- Register and log in to a personal account.
- Add, view, update, and delete expense records.
- Organize and monitor budgets.
- Create and track financial goals.
- View monthly financial reports and summaries.
- View advisor-provided financial advice (`/user/advice`) scoped strictly to the authenticated user.
- Submit CSRF-protected platform feedback and track status history (`/user/feedback`) with Post/Redirect/Get.
- Access a role-protected user dashboard.

### Advisor Features

- Access a dedicated advisor area.
- Create and manage financial advice.
- Manage advisor-related interactions.

### Admin Features

- Access a protected administration dashboard.
- Provision user accounts.
- Review and manage feedback records.

### Interface and Usability

- Responsive layouts for desktop, tablet, and mobile.
- Consistent navigation and reusable JSP layout fragments.
- Form validation and clear application feedback.
- FinTech-inspired dashboard and page styling.

## Technology Stack

| Area | Technology |
|---|---|
| Language | Java 17 |
| Web layer | Jakarta Servlets 6.0 |
| View layer | JSP, HTML, CSS, JavaScript |
| Database | MySQL |
| Database access | JDBC |
| Build tool | Apache Maven |
| Application server | Apache Tomcat 10.1 |
| Testing | JUnit 5 |
| Packaging | WAR |

## Application Roles

| Role | Access |
|---|---|
| `USER` | User dashboard, expenses, budgets, goals, reports, advisor advice, and feedback |
| `ADVISOR` | Advisor dashboard and advice/interactions |
| `ADMIN` | Admin dashboard and administrative operations |

Access is enforced on the server. Hiding a link in the interface is not treated as an authorization control; protected routes are checked by the authentication filter.

## Application Architecture

The application uses a layered structure:

1. **Servlet layer** — receives HTTP requests, validates request data, and coordinates application operations.
2. **Service layer** — contains business rules and application logic.
3. **DAO layer** — performs database operations through JDBC.
4. **Model layer** — represents application entities and data.
5. **JSP layer** — renders server-side views. JSP files are kept under `WEB-INF/views` so they are not directly accessible as public resources.

This separation keeps presentation, request handling, business logic, and persistence responsibilities distinct.

## Security

Security controls implemented in the application include:

- **Authentication:** login and registration are handled through dedicated authentication servlet routes.
- **Role-based authorization:** protected `/user/*`, `/advisor/*`, and `/admin/*` routes require the corresponding authenticated role.
- **Password hashing:** passwords are stored using PBKDF2-HMAC-SHA256 with 600,000 iterations rather than as plain text.
- **Session protection:** the session identifier is changed after successful login.
- **Minimal session data:** the session stores the authenticated user ID rather than a complete user object.
- **CSRF protection:** state-changing requests are protected with CSRF tokens.
- **Output escaping:** user-controlled content is escaped before being rendered into HTML.
- **Database safety:** database access uses prepared statements for parameterized queries.

> For deployment, use strong database credentials, keep secrets out of source control, and run the application over HTTPS.

## Prerequisites

Install the following software:

- JDK 17
- Apache Maven
- MySQL Server
- Apache Tomcat 10.1
- Git

The application uses Jakarta Servlet APIs and is intended for a Jakarta-compatible Tomcat 10.1 environment.

## Database Setup

1. Start the MySQL server.
2. Create the application database:

   ```sql
   CREATE DATABASE pfm_db;
   ```

3. From the repository root, execute the database schema script:

   ```bash
   mysql -u YOUR_MYSQL_USER -p pfm_db < schema.sql
   ```

4. Review the SQL migration files in the repository before applying them. Apply migrations in their documented order when setting up from an earlier schema version; do not reapply a migration to a database where its changes already exist.
5. Configure the application's database connection using the provided `db.properties.example` template and the configuration location expected by `DBConnectionUtil`.
6. Set your local MySQL username, password, host, port, and database name. Do not commit real credentials.

The database contains tables for users, expenses, budgets, goals, advice, feedback, and advisor interactions.

## Build and Deployment

### 1. Clone the repository

```bash
git clone https://github.com/Taqi-Warsi/personal-finance-management.git
cd personal-finance-management
```

### 2. Configure the database

Complete the [Database Setup](#database-setup) steps and verify that MySQL is running and the application can load its database configuration.

### 3. Build the WAR

```bash
mvn clean package
```

The build produces:

```text
target/personal-finance-platform.war
```

### 4. Deploy to Tomcat

Copy the WAR file into Tomcat's `webapps` directory:

```text
<TOMCAT_HOME>/webapps/personal-finance-platform.war
```

Start or restart Tomcat. Tomcat should deploy the application under the context path:

```text
/personal-finance-platform
```

### 5. Open the application

Visit:

```text
http://localhost:8080/personal-finance-platform/
```

If Tomcat uses a different port or context path in your environment, update the URL accordingly.

### Windows note

If Maven is not available on your system `PATH`, run Maven using the full path to your Maven executable, or configure Maven and Java environment variables first. Ensure `JAVA_HOME` points to a compatible JDK.

## Application Routes

| Route | Purpose |
|---|---|
| `/` | Public home page |
| `/health` | Application health endpoint |
| `/login` | User login |
| `/register` | User registration |
| `/logout` | Logout |
| `/user/expenses` | Expense management |
| `/user/budgets` | Budget management |
| `/user/goals` | Financial goal management |
| `/user/reports` | Financial reports |
| `/user/advice` | User advisor advice (read-only) |
| `/user/feedback` | User feedback submission and history |
| `/advisor/advice` | Advisor workspace |
| `/admin/dashboard` | Administration dashboard |

Protected routes require authentication and the appropriate role.

## Testing

Run the complete automated test suite with:

```bash
mvn clean test
```

Build the application and run the tests with:

```bash
mvn clean package
```

The project test suite covers service-layer behavior, database integration, authentication, access control, and servlet workflows.

The latest project validation recorded **200 tests passed (138 unit + 62 integration) with 0 failures, 0 errors, and 0 skipped tests**. Live Tomcat 10.1 verification confirmed `USER` registration/login, dashboard navigation, `/user/advice` viewing, and `/user/feedback` submission and history. Test results can vary with local Java, Maven, and MySQL configuration.

## Project Structure

The repository is organized around the following areas:

```text
personal-finance-management/
├── src/
│   ├── main/
│   │   ├── java/             # Servlets, services, DAOs, models, and utilities
│   │   ├── resources/        # Application configuration resources
│   │   └── webapp/
│   │       └── WEB-INF/
│   │           └── views/   # Protected JSP views and reusable includes
│   └── test/
│       └── java/            # Unit, integration, and servlet tests
├── design-system/
│   └── MASTER.md            # UI design system reference
├── schema.sql               # Database schema
├── migration_01_constraints.sql
├── migration_02_goals.sql
├── db.properties.example    # Example database configuration
├── pom.xml                  # Maven build configuration
└── README.md
```

Some package-level files may be organized into additional subdirectories within `src/main/java` and `src/test/java`.

## Known Scope and Future Enhancements

The current implementation focuses on core personal-finance workflows, role-based access, and the Servlet/JSP application architecture.

Possible future improvements include:

- Automated CI checks through GitHub Actions.
- Additional reporting visualizations and export options.
- More end-to-end tests against a clean, reproducible database environment.

These are potential extensions and should not be interpreted as features already completed.

## Troubleshooting

### Tomcat does not start

- Confirm that `JAVA_HOME` points to a compatible JDK.
- Check that the configured Tomcat version is 10.1.
- Review Tomcat's console output and log files for the first startup error.

### Database connection fails

- Confirm that MySQL is running.
- Verify the database name, host, port, username, and password.
- Confirm that the database configuration is available to the application at runtime.
- Check that the MySQL JDBC driver is included in the WAR.

### Application returns 404

- Confirm that `personal-finance-platform.war` is present in Tomcat's `webapps` directory.
- Check that Tomcat completed deployment successfully.
- Verify the context path and port in the browser URL.

### A protected page returns 403

The signed-in account may not have the role required for that route. Use an account with the appropriate role.

## Author

-**Prince Mehta**
-**Taqi warsi**
-**Shivam Dwivedi**
-**Nilesh kumar**


Project: **Personal Finance Management Platform**

GitHub: https://github.com/Taqi-Warsi/personal-finance-management

---

*Developed as a Java web application project using Jakarta Servlets, JSP, JDBC, MySQL, Maven, and Apache Tomcat.*
