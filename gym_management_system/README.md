# Gym Management System

A full-stack Gym Management System built with **Python Flask**, **Bootstrap 5**, **JavaScript**, and **MySQL 8.0** (`mysql-connector-python`), connected directly to the existing `GymManagementDB` database.

## Features

- **Dark Gym-Inspired Dashboard**: Real-time KPI cards (Total Members, Total Trainers, Active Memberships, Total Revenue), Recent Payments, Recent Attendance, and Membership Plan Breakdown.
- **Complete CRUD Across All 7 Modules**:
  - **Members**: Add, search, filter by gender, edit, and delete with confirmation.
  - **Trainers**: Manage trainers, specializations, contact info, and salaries.
  - **Membership Plans**: Configure plan names, durations (months), pricing, and descriptions.
  - **Memberships**: Assign plans to members with automatic end-date calculation from plan duration and status tracking (`Active`, `Pending`, `Expired`, `Cancelled`).
  - **Payments**: Record fees with automatic plan-price prefill, method/status filtering, and live filtered totals.
  - **Workout Plans**: Assign personalized workout routines linking members and trainers.
  - **Attendance**: Log daily check-in and check-out times with date and member filtering.
- **SQL & Stored Procedures**: Full schema documentation, 12 analytical queries, and 5 stored procedures in `database/gym_management.sql`.
- **Data Analysis Notebook**: Interactive database inspection, CRUD demonstrations, SQL query outputs, stored procedure calls, and visualizations in `notebooks/Gym_Management_System.ipynb`.

## Project Structure

```text
gym)_management/
├── app.py                              # Flask application and all CRUD routes
├── config.py                           # Environment-based configuration
├── db.py                               # Reusable MySQL connection & query helpers
├── requirements.txt                    # Python dependencies
├── .env.example                        # Environment variable template
├── .gitignore                          # Git ignore rules
├── database/
│   └── gym_management.sql              # Schema, indexes, sample data, 12 queries & stored procedures
├── notebooks/
│   └── Gym_Management_System.ipynb     # Executed Jupyter Notebook with analysis & charts
├── static/
│   ├── css/
│   │   └── style.css                   # Custom dark gym theme styles
│   └── js/
│       └── main.js                     # Modals, validation, auto end-date & payment prefill
├── templates/
│   ├── base.html
│   ├── dashboard.html
│   ├── members.html
│   ├── trainers.html
│   ├── membership_plans.html
│   ├── memberships.html
│   ├── payments.html
│   ├── workout_plans.html
│   └── attendance.html
└── README.md
```

## Setup & Installation

### 1. Configure Environment Variables

Copy `.env.example` to `.env` and fill in your MySQL credentials:

```env
DB_HOST=localhost
DB_PORT=3306
DB_USER=root
DB_PASSWORD=your_mysql_password
DB_NAME=GymManagementDB
SECRET_KEY=your-random-secret-key
FLASK_DEBUG=True
```

### 2. Create Virtual Environment & Install Dependencies

On Windows (PowerShell):

```powershell
py -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
```

### 3. Database Setup

If `GymManagementDB` already exists in MySQL 8.0, **do not drop or recreate tables**.  
If you need to initialize a fresh database or add the stored procedures, inspect and run the relevant sections of `database/gym_management.sql`.

### 4. Run the Flask Application

```powershell
.\.venv\Scripts\python.exe app.py
```

Open your browser at `http://127.0.0.1:5000`.

### 5. Run the Jupyter Notebook

```powershell
.\.venv\Scripts\python.exe -m jupyter notebook notebooks/Gym_Management_System.ipynb
```

## Security Practices

- Database credentials are loaded from `.env` via `python-dotenv` and never hardcoded.
- All SQL statements use `%s` parameterized queries via `mysql-connector-python` to prevent SQL injection.
- Foreign key integrity is preserved; deleting parent records with active dependencies displays a friendly validation message instead of crashing.
