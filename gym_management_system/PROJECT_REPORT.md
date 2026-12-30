# Gym Management System — Project Report

**Project Directory:** `c:\Users\S Y S\Desktop\gym)_management`  
**Database:** `GymManagementDB` (MySQL 8.0)  
**Backend:** Python 3.12.1, Flask 3.1.3, `mysql-connector-python`, `python-dotenv`  
**Frontend:** HTML5, CSS3, Bootstrap 5.3.3, Bootstrap Icons 1.11.3, JavaScript  
**Analytics:** Jupyter Notebook (`pandas`, `matplotlib`, `seaborn`)  
**Date:** December 22, 2026  

---

## 1. Executive Summary

The **Gym Management System** is a full-stack web application and database analytics suite built around an existing MySQL 8.0 database (`GymManagementDB`). All 7 existing tables (`Members`, `Trainers`, `MembershipPlans`, `Memberships`, `Payments`, `WorkoutPlans`, `Attendance`) and their existing records were preserved without dropping, renaming, or altering table structures.

The system delivers:
- A **modern dark gym-inspired web dashboard** with live database statistics.
- **Complete Create, Read, Update, and Delete (CRUD)** operations across all 7 modules with search, filtering, form validation, and delete confirmation modals.
- A **comprehensive SQL script** (`database/gym_management.sql`) containing table definitions, constraints, indexes, sample data, 12 analytical queries, and 5 stored procedures.
- An **executed Jupyter Notebook** (`notebooks/Gym_Management_System.ipynb`) demonstrating database inspection, non-destructive CRUD, SQL queries, stored procedures, and data visualizations.

---

## 2. System Architecture

```mermaid
flowchart LR
    UI["Bootstrap 5 Dark UI (HTML / CSS / JS)"] -->|"HTTP GET / POST"| Flask["Flask App (app.py)"]
    Flask -->|"Config & Secrets"| Cfg["Config (config.py + .env)"]
    Flask -->|"Parameterized SQL"| DB["DB Helper Layer (db.py)"]
    DB -->|"mysql-connector-python"| MySQL[("MySQL 8.0: GymManagementDB")]
    NB["Jupyter Notebook (Gym_Management_System.ipynb)"] -->|"mysql-connector-python + .env"| MySQL
```

### Architectural Components
- **`config.py`**: Loads environment variables (`DB_HOST`, `DB_PORT`, `DB_USER`, `DB_PASSWORD`, `DB_NAME`, `SECRET_KEY`, `FLASK_DEBUG`) via `python-dotenv`.
- **`db.py`**: Manages database connections (`get_db_cursor`), read queries (`fetch_all`, `fetch_one`), write transactions (`execute_query` with automatic commit/rollback), and friendly error formatting (`format_db_error`).
- **`app.py`**: Defines all Flask routes, input parsing/validation helpers (`clean_str`, `parse_int`, `parse_decimal`, `parse_date_str`, `parse_time_str`, `run_db_action`), custom Jinja filters (`format_time`, `format_time_input`), and dashboard/CRUD handlers.
- **`templates/` & `static/`**: Modular Jinja2 templates inheriting from `base.html`, styled with `static/css/style.css` and enhanced with `static/js/main.js`.

---

## 3. Database Schema (`GymManagementDB`)

```mermaid
erDiagram
    Members ||--o{ Memberships : "enrolls in"
    MembershipPlans ||--o{ Memberships : "defines"
    Memberships ||--o{ Payments : "billed via"
    Members ||--o{ WorkoutPlans : "follows"
    Trainers ||--o{ WorkoutPlans : "designs"
    Members ||--o{ Attendance : "logs"

    Members {
        int MemberID PK
        varchar FirstName
        varchar LastName
        varchar Gender
        date DateOfBirth
        varchar Phone
        varchar Email UK
        date JoinDate
    }
    Trainers {
        int TrainerID PK
        varchar FirstName
        varchar LastName
        varchar Specialization
        varchar Phone
        varchar Email UK
        decimal Salary
    }
    MembershipPlans {
        int PlanID PK
        varchar PlanName
        int DurationMonths
        decimal Price
        varchar Description
    }
    Memberships {
        int MembershipID PK
        int MemberID FK
        int PlanID FK
        date StartDate
        date EndDate
        varchar Status
    }
    Payments {
        int PaymentID PK
        int MembershipID FK
        date PaymentDate
        decimal Amount
        varchar PaymentMethod
        varchar PaymentStatus
    }
    WorkoutPlans {
        int WorkoutPlanID PK
        int MemberID FK
        int TrainerID FK
        varchar PlanName
        varchar Description
        date StartDate
        date EndDate
    }
    Attendance {
        int AttendanceID PK
        int MemberID FK
        date AttendanceDate
        time CheckInTime
        time CheckOutTime
    }
```

### Verified Table Summary

| Table | Primary Key | Foreign Keys | Constraints / Defaults | Current Rows |
|---|---|---|---|:---:|
| `Members` | `MemberID` (AI) | — | `FirstName`, `LastName`, `JoinDate` NOT NULL; `Email` UNIQUE | 5 |
| `Trainers` | `TrainerID` (AI) | — | `FirstName`, `LastName` NOT NULL; `Email` UNIQUE | 3 |
| `MembershipPlans` | `PlanID` (AI) | — | `PlanName`, `DurationMonths`, `Price` NOT NULL | 4 |
| `Memberships` | `MembershipID` (AI) | `MemberID`, `PlanID` | `Status` default `'Active'` | 5 |
| `Payments` | `PaymentID` (AI) | `MembershipID` | `PaymentStatus` default `'Paid'` | 5 |
| `WorkoutPlans` | `WorkoutPlanID` (AI) | `MemberID`, `TrainerID` | `PlanName` NOT NULL | 5 |
| `Attendance` | `AttendanceID` (AI) | `MemberID` | `AttendanceDate` NOT NULL | 5 |

---

## 4. Application Features & Modules

### 4.1 Dashboard (`/`)
Displays real-time statistics queried directly from `GymManagementDB`:
- **Total Members:** `5`
- **Total Trainers:** `3`
- **Active Memberships:** `4`
- **Total Revenue (Paid):** `Rs. 50,000.00` (with `Rs. 3,000.00` pending)
- **Recent Payments Table:** Latest transactions joined with member and plan names.
- **Recent Attendance Table:** Latest check-in and check-out logs.
- **Membership Plan Breakdown:** Total and active enrollments per plan.

### 4.2 CRUD Modules

| Module | Routes | Search & Filters | Smart UI / Validation Features |
|---|---|---|---|
| **Members** | `/members`, `/members/add`, `/members/edit/<id>`, `/members/delete/<id>` | Search (name/email/phone), Gender filter | Unique `Email` conflict handling; FK delete protection |
| **Trainers** | `/trainers`, `/trainers/add`, `/trainers/edit/<id>`, `/trainers/delete/<id>` | Search (name/email/specialization), Specialization filter | Non-negative `Salary` validation; FK delete protection |
| **Membership Plans** | `/plans`, `/plans/add`, `/plans/edit/<id>`, `/plans/delete/<id>` | Search (plan name/description) | `DurationMonths > 0` and `Price >= 0` checks |
| **Memberships** | `/memberships`, `/memberships/add`, `/memberships/edit/<id>`, `/memberships/delete/<id>` | Search (member/plan), Status filter | Auto-calculates `EndDate` from `DurationMonths` + `StartDate`; checks `EndDate >= StartDate` |
| **Payments** | `/payments`, `/payments/add`, `/payments/edit/<id>`, `/payments/delete/<id>` | Search (member/plan), Method & Status filters | Auto-prefills `Amount` from selected membership's plan price; displays filtered paid total |
| **Workout Plans** | `/workouts`, `/workouts/add`, `/workouts/edit/<id>`, `/workouts/delete/<id>` | Search (plan/member/description), Trainer filter | Links `MemberID` & `TrainerID`; validates `EndDate >= StartDate` |
| **Attendance** | `/attendance`, `/attendance/add`, `/attendance/edit/<id>`, `/attendance/delete/<id>` | Search (member name), Date filter | Formats MySQL `TIME` (`timedelta`) cleanly; validates `CheckOutTime >= CheckInTime` |

---

## 5. SQL Queries, Stored Procedures & Data Insights

`database/gym_management.sql` documents the full schema, `CHECK` constraints, secondary indexes, sample inserts, **12 operational/analytical queries**, and **5 stored procedures** (registered in `GymManagementDB`):

1. `sp_GetDashboardSummary()` — Returns total members, total trainers, active memberships, paid revenue, and pending revenue.
2. `sp_GetMemberProfile(IN p_MemberID INT)` — Returns a member's details, memberships, and assigned workout plans.
3. `sp_EnrollMemberInPlan(...)` — Transactional enrollment that calculates `EndDate` from `DurationMonths`, creates the `Memberships` row, and logs the initial `Payments` row.
4. `sp_LogMemberAttendance(...)` — Inserts a new attendance record and returns `NewAttendanceID`.
5. `sp_ExpireOverdueMemberships(IN p_AsOfDate DATE)` — Marks active memberships with `EndDate < p_AsOfDate` as `'Expired'`.

### Key Observed Database Metrics

- **Plan Enrollments:** `Basic` (2 enrollments, Rs. 3,000.00/mo), `Standard` (1, Rs. 8,000.00/3 mo), `Premium` (1, Rs. 14,000.00/6 mo), `Annual` (1, Rs. 25,000.00/12 mo).
- **Payment Methods:** `Cash` (2 payments, Rs. 28,000.00), `Online` (1 payment, Rs. 14,000.00), `Card` (2 payments, Rs. 11,000.00 including 1 pending Rs. 3,000.00).
- **Trainer Workload:** Hamza Khan (Weight Training, Rs. 45,000.00 — 2 workout plans), Bilal Ahmed (Cardio Training, Rs. 40,000.00 — 2 workout plans), Usman Raza (Bodybuilding, Rs. 50,000.00 — 1 workout plan).

---

## 6. Jupyter Notebook (`notebooks/Gym_Management_System.ipynb`)

The notebook was executed end-to-end against `GymManagementDB` via `jupyter nbconvert --to notebook --execute --inplace` (**9 code cells, 0 errors, 2 embedded PNG visualizations**):
- Connects securely via `.env`.
- Inspects `SHOW TABLES` and `INFORMATION_SCHEMA.COLUMNS`.
- Displays row counts and previews for all 7 tables.
- Demonstrates Create, Read, Update, and Delete on a temporary `Notebook TestUser` record and cleans it up.
- Executes analytical SQL queries and stored procedures (`sp_GetDashboardSummary`, `sp_GetMemberProfile(1)`).
- Generates charts for **Collected Revenue by Membership Plan**, **Payment Amount Share by Method**, and **Assigned Workout Plans per Trainer**.

---

## 7. Security & Reliability Practices

- **Credential Protection:** All MySQL credentials live in `.env` (git-ignored) and are read via `python-dotenv`; `.env.example` provides a safe template without secrets.
- **SQL Injection Prevention:** Every query in `app.py` and the Jupyter Notebook uses parameterized `%s` placeholders via `mysql-connector-python`.
- **Referential Integrity:** Deleting parent records referenced by child rows (e.g., deleting a Member with active Memberships) is caught cleanly via `ER_ROW_IS_REFERENCED_2` and surfaced as a clear flash error message.
- **Input Validation:** Client-side Bootstrap 5 validation plus server-side type, range, and date/time validation.

---

## 8. Testing & Verification Results

| Verification Check | Scope | Result |
|---|---|---|
| **Database Schema & Data Integrity** | All 7 tables in `GymManagementDB` | Passed — original row counts (`5, 3, 4, 5, 5, 5, 5`) preserved |
| **SQL Script Queries** | 12 analytical queries in `database/gym_management.sql` | Passed (`EXIT: 0`) |
| **Stored Procedures** | All 5 procedures registered in `GymManagementDB` | Passed (`EXIT: 0`) |
| **Full CRUD Cycle** | Create, Read, Update, Delete across all 7 modules + cleanup | Passed across all 7 modules |
| **Post-Edit Flask & Live HTTP Verification** | All 15 GET/filter routes (`HTTP 200`), required-field validation, FK delete protection, member CRUD round-trip, live HTTP check on `/` | Passed (`[PASS] Post-edit verification succeeded.`) |
| **Jupyter Notebook Execution** | `nbconvert --execute` across all 9 code cells | Passed (`EXIT: 0`, 0 errors, 2 embedded charts) |

---

## 9. Project File Inventory

- [app.py](file:///c:/Users/S%20Y%20S/Desktop/gym)_management/app.py) — Flask application and all CRUD routes
- [config.py](file:///c:/Users/S%20Y%20S/Desktop/gym)_management/config.py) — Environment configuration loader
- [db.py](file:///c:/Users/S%20Y%20S/Desktop/gym)_management/db.py) — MySQL connection context manager & error helpers
- [requirements.txt](file:///c:/Users/S%20Y%20S/Desktop/gym)_management/requirements.txt) — Python dependencies
- [.env.example](file:///c:/Users/S%20Y%20S/Desktop/gym)_management/.env.example) & [.gitignore](file:///c:/Users/S%20Y%20S/Desktop/gym)_management/.gitignore) — Environment template and ignore rules
- [database/gym_management.sql](file:///c:/Users/S%20Y%20S/Desktop/gym)_management/database/gym_management.sql) — Full SQL schema, indexes, sample data, 12 queries, 5 stored procedures
- [notebooks/Gym_Management_System.ipynb](file:///c:/Users/S%20Y%20S/Desktop/gym)_management/notebooks/Gym_Management_System.ipynb) — Executed analytics & demonstration notebook
- [static/css/style.css](file:///c:/Users/S%20Y%20S/Desktop/gym)_management/static/css/style.css) & [static/js/main.js](file:///c:/Users/S%20Y%20S/Desktop/gym)_management/static/js/main.js) — Custom dark styling & interactive modal/form logic
- `templates/` — `base.html`, `dashboard.html`, `members.html`, `trainers.html`, `membership_plans.html`, `memberships.html`, `payments.html`, `workout_plans.html`, `attendance.html`
- [README.md](file:///c:/Users/S%20Y%20S/Desktop/gym)_management/README.md) & [PROJECT_REPORT.md](file:///c:/Users/S%20Y%20S/Desktop/gym)_management/PROJECT_REPORT.md) — Setup guide and project report

---

## 10. Conclusion & Possible Future Enhancements

The Gym Management System delivers a complete, tested, and beginner-friendly full-stack solution integrated directly with `GymManagementDB`. Future enhancements could include role-based authentication (admin vs. trainer login), automated daily membership expiration scheduling using `sp_ExpireOverdueMemberships`, and PDF/CSV receipt exports for payments.
