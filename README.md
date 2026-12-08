# FINORA — Online Personal Finance Management Platform

<p align="center">
  <strong>Your Money. Your Direction.</strong><br/>
  A smarter way to track, manage, and grow your financial future.
</p>

<p align="center">
  <strong>Developed by</strong><br/>
  Prince Mehta · Mohd. Taqi · Shivam Dwevidi · Nilesh Kumar
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-17-orange?logo=openjdk" alt="Java 17"/>
  <img src="https://img.shields.io/badge/Jakarta%20Servlet-6.0-blue" alt="Jakarta Servlet 6.0"/>
  <img src="https://img.shields.io/badge/MySQL-Database-4479A1?logo=mysql&logoColor=white" alt="MySQL"/>
  <img src="https://img.shields.io/badge/Apache%20Tomcat-10.1-F8DC75?logo=apachetomcat&logoColor=black" alt="Tomcat 10.1"/>
  <img src="https://img.shields.io/badge/Maven-Build-C71A36?logo=apachemaven&logoColor=white" alt="Maven"/>
  <img src="https://img.shields.io/badge/Tests-200%20Passed-success" alt="Tests"/>
</p>

---

## 1. Project Overview

**FINORA** is a web-based Online Personal Finance Management Platform developed using Java Servlets, JSP, JDBC, and MySQL.

The platform helps users manage their personal finances through expense tracking, budget planning, financial goal management, monthly reports, and advisor recommendations.

FINORA also provides dedicated workspaces for financial advisors and administrators, creating a role-based environment for managing financial guidance, user interactions, accounts, and feedback.

The project follows a layered architecture and uses Jakarta Servlets to handle HTTP requests, business services to process application logic, and Data Access Objects (DAOs) to communicate with the MySQL database.

## 2. Problem Statement

Managing personal finances can become difficult when expenses, budgets, savings goals, and financial advice are spread across different tools or tracked manually.

Common challenges include:

- Lack of a centralized platform for personal financial management.
- Difficulty monitoring expenses and monthly spending patterns.
- Poor visibility into budget utilization.
- Lack of structured financial goal tracking.
- Limited access to organized financial recommendations.
- Difficulty managing user feedback and advisor interactions.

FINORA addresses these challenges through a centralized platform that brings essential personal finance management features together.

## 3. Project Objectives

- Develop a centralized personal finance management system.
- Allow users to record and monitor their expenses.
- Enable users to create budgets and track their utilization.
- Support financial goal creation and contribution tracking.
- Generate monthly financial reports.
- Provide a dedicated advisor workspace for financial recommendations.
- Provide administrative tools for account provisioning and feedback management.
- Implement secure authentication and role-based authorization.
- Demonstrate practical implementation of Java Servlets and JDBC.

## 4. Key Features

### User Module

| Feature | Description |
|---|---|
| User Registration | Create a personal account. |
| Secure Login | Authenticate users securely. |
| Expense Management | Add, view, update, and delete expense records. |
| Budget Management | Create and manage budgets and monitor spending. |
| Financial Goals | Create savings goals and track contributions. |
| Monthly Reports | Review monthly financial activity and summaries. |
| Advisor Advice | View financial recommendations shared by advisors. |
| Feedback | Submit feedback and view its status. |

### Advisor Module

| Feature | Description |
|---|---|
| Advisor Dashboard | Access the advisor workspace. |
| Advice Management | Create, view, update, and delete financial advice. |
| User Interactions | Send and view interactions related to financial guidance. |

### Admin Module

| Feature | Description |
|---|---|
| Admin Dashboard | Access administrative functionality. |
| Account Provisioning | Create USER and ADVISOR accounts. |
| Feedback Management | Review feedback and update its status. |

## 5. Technology Stack

| Category | Technology |
|---|---|
| Programming Language | Java 17 |
| Web Technology | Jakarta Servlets 6.0 |
| Presentation Layer | JSP, HTML, CSS, JavaScript |
| Backend | Java Servlets and Service Classes |
| Database Connectivity | JDBC |
| Database | MySQL |
| Web Server | Apache Tomcat 10.1 |
| Build Tool | Apache Maven |
| Testing | JUnit 5 |
| Project Packaging | WAR |
| Version Control | Git and GitHub |

**Note:** FINORA uses Java Servlets and a layered Java architecture. It does not use Spring or Spring Boot.

## 6. System Architecture

FINORA follows a layered architecture that separates presentation, request handling, business logic, and database operations.

```mermaid
flowchart TD
    A[User / Advisor / Admin] --> B[Browser]
    B --> C[JSP Presentation Layer]
    C --> D[Authentication Filter]
    D --> E[Java Servlet Controller]
    E --> F[Service Layer]
    F --> G[DAO Layer]
    G --> H[MySQL Database]
    H --> G
    G --> F
    F --> E
    E --> C
    C --> B
```

### Architecture Layers

1. **Presentation Layer — JSP:** Displays application pages and user interfaces.
2. **Filter Layer — Authentication Filter:** Validates authentication and role-based access.
3. **Controller Layer — Servlets:** Handles HTTP requests and routes application operations.
4. **Service Layer:** Contains business rules and application logic.
5. **Data Access Layer — DAO:** Handles database operations through JDBC.
6. **Database Layer — MySQL:** Stores user accounts, expenses, budgets, goals, advice, interactions, and feedback.

This separation improves maintainability, readability, and testability.

## 7. Database Design

The application uses a MySQL database named `pfm_db`.

It contains seven primary tables:

| Table | Purpose |
|---|---|
| `users` | Stores user, advisor, and administrator account information. |
| `expenses` | Stores users' expense records. |
| `budgets` | Stores budget information and spending limits. |
| `goals` | Stores financial goals and contribution-related information. |
| `advice` | Stores financial recommendations created by advisors. |
| `interactions` | Stores advisor-user interaction records. |
| `feedback` | Stores user feedback and its management status. |

The database is accessed through JDBC and the DAO layer.

## 8. Security Implementation

Security is an important part of FINORA. The application implements multiple protections:

- **Password Hashing:** Passwords are protected using PBKDF2-HMAC-SHA256 with 600,000 iterations.
- **Role-Based Access Control:** Separate access rules are enforced for USER, ADVISOR, and ADMIN roles.
- **Authentication Filter:** Requests to protected routes are checked before reaching the application.
- **Session Security:** The session ID is changed after successful login to help prevent session fixation.
- **CSRF Protection:** State-changing operations are protected using CSRF tokens.
- **Prepared Statements:** JDBC prepared statements are used to reduce SQL injection risks.
- **HTML Escaping:** User-controlled content is escaped before being rendered.
- **Ownership Validation:** Service-layer checks help ensure users can access only records they are authorized to manage.

### Role-Based Route Protection

| Route | Access |
|---|---|
| `/` | Public |
| `/health` | Public |
| `/login` | Public |
| `/register` | Public |
| `/logout` | Authenticated session |
| `/user/*` | USER |
| `/advisor/*` | ADVISOR |
| `/admin/*` | ADMIN |

## 9. Application Modules

The main application routes include:

| Module | Route |
|---|---|
| Public Landing Page | `/` |
| Login | `/login` |
| Registration | `/register` |
| Expense Management | `/user/expenses` |
| Budget Management | `/user/budgets` |
| Financial Goals | `/user/goals` |
| Monthly Reports | `/user/reports` |
| User Advice | `/user/advice` |
| User Feedback | `/user/feedback` |
| Advisor Workspace | `/advisor/advice` |
| Admin Dashboard | `/admin/dashboard` |

## 10. User Interface

FINORA uses a modern FinTech-inspired visual identity designed around clarity, readability, and a consistent user experience.

### Brand Identity

- **Brand Name:** FINORA
- **Tagline:** Your Money. Your Direction.
- **Primary Background:** Obsidian Black — `#080808`
- **Accent Color:** Laser Crimson — `#D41514`
- **Secondary Color:** Chrome Silver — `#CDCBCA`

The interface includes dedicated experiences for public visitors, users, financial advisors, and administrators.

The responsive layout was checked across desktop, tablet, and mobile viewport sizes.

## 11. Installation and Setup

Follow these steps to run FINORA locally.

### Prerequisites

Install the following:

- Java Development Kit (JDK) 17 or compatible newer JDK.
- Apache Maven.
- MySQL Server.
- Apache Tomcat 10.1.
- Git.

### Step 1: Clone the Repository

```bash
git clone https://github.com/Taqi-Warsi/personal-finance-management.git
```

Navigate to the project directory:

```bash
cd personal-finance-management
```

### Step 2: Create the Database

Open MySQL and execute:

```sql
CREATE DATABASE pfm_db;
```

Configure the database connection in the project's database connection utility using your local MySQL settings.

Make sure the database connection uses:

- Database: `pfm_db`
- Your MySQL username
- Your MySQL password
- The correct MySQL JDBC URL and port

Apply the database schema and any required migration scripts included in the repository before running the application.

### Step 3: Configure Database Credentials

Update the database connection configuration to match your local environment.

**Important:** Do not commit personal database passwords, API keys, or other secrets to GitHub.

### Step 4: Build the Project

Run the following command from the project root:

```bash
mvn clean package
```

Maven compiles the Java source code, runs the automated tests, and packages the application as a WAR file.

The generated WAR file will be located at:

```text
target/personal-finance-platform.war
```

### Step 5: Deploy to Apache Tomcat

Copy the generated WAR file into the Tomcat `webapps` directory.

For example:

```text
apache-tomcat-10.1/
    webapps/
        personal-finance-platform.war
```

Start the Tomcat server.

### Step 6: Open the Application

Open the following URL in your browser:

```text
http://localhost:8080/personal-finance-platform/
```

The FINORA landing page should now be accessible.

## 12. Testing and Quality Assurance

The application was verified through automated tests and manual web application checks.

### Automated Testing

The final Maven verification reported:

| Metric | Result |
|---|---:|
| Total Tests | 200 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 0 |
| Build Status | SUCCESS |

Run the test suite using:

```bash
mvn test
```

Run a complete clean build using:

```bash
mvn clean package
```

### Functional Testing

The following workflows were verified:

- User registration and login.
- Expense creation and management.
- Budget creation and management.
- Financial goal creation and contribution tracking.
- Monthly report generation.
- Advisor advice management.
- Advisor-user interactions.
- Administrative account provisioning.
- Feedback submission and management.
- Logout and session handling.

### Security Testing

- Role-based access restrictions.
- Unauthorized route access.
- CSRF protection on state-changing operations.
- Session handling and logout.
- User data ownership checks.

### UI and Browser Testing

- Application screens checked across desktop, tablet, and mobile viewport sizes.
- No page-level horizontal overflow found in the tested viewport sizes.
- No browser console errors reported.
- No failed network requests reported during the final browser QA.

## 13. Project Structure

The project follows a layered Maven web application structure.

```text
personal-finance-management/
│
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── [Application Java Packages]
│   │   │       ├── controller/
│   │   │       ├── service/
│   │   │       ├── dao/
│   │   │       ├── model/
│   │   │       └── util/
│   │   │
│   │   ├── resources/
│   │   │
│   │   └── webapp/
│   │       └── WEB-INF/
│   │           └── views/
│   │
│   └── test/
│       └── java/
│
├── ui-reference/
│   └── [UI design reference images]
│
├── pom.xml
└── README.md
```

*The package names and folder layout above illustrate the application's logical organization. Refer to the repository for the exact source structure.*

## 14. Future Enhancements

Potential future improvements include:

- Interactive financial analytics and visualization.
- Exportable financial reports in PDF and CSV formats.
- Recurring expense tracking.
- Custom budget alerts and notifications.
- More advanced savings goal insights.
- Additional financial planning tools.
- Automated database backup and recovery support.

These are possible extensions and are not represented as currently implemented features.

## 15. Learning Outcomes

Developing FINORA provided practical experience in:

- Java web application development using Jakarta Servlets.
- JSP-based presentation and request handling.
- JDBC and MySQL database integration.
- Layered software architecture.
- Authentication and role-based authorization.
- Secure session and request handling.
- CRUD operations and business logic implementation.
- Maven-based project management and WAR deployment.
- Automated testing with JUnit 5.
- Git and GitHub version control.

## 16. Project Information

| Detail | Information |
|---|---|
| Project Name | FINORA |
| Project Type | Online Personal Finance Management Platform |
| Authors | Prince Mehta, Mohd. Taqi, Shivam Dwevidi, Nilesh Kumar |
| Programming Language | Java |
| Architecture | Layered Architecture |
| Backend Technology | Jakarta Servlets |
| Database | MySQL |
| Server | Apache Tomcat 10.1 |
| Build Tool | Maven |
| Repository | GitHub |

## 17. GitHub Repository

<p align="center">
  <a href="https://github.com/Taqi-Warsi/personal-finance-management">
    <strong>View FINORA Source Code on GitHub</strong>
  </a>
</p>

**Repository URL:**  
https://github.com/Taqi-Warsi/personal-finance-management

---

<p align="center">
  <strong>FINORA</strong><br/>
  Your Money. Your Direction.
</p>

<p align="center">
  Developed by Prince Mehta, Mohd. Taqi, Shivam Dwevidi, and Nilesh Kumar.<br/>
  Built with Java, Jakarta Servlets, JSP, JDBC, and MySQL.
</p>
